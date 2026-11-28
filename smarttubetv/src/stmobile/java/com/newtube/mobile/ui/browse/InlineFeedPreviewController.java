package com.newtube.mobile.ui.browse;

import android.content.Context;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import androidx.annotation.NonNull;
import androidx.media3.common.MediaItem;
import androidx.media3.common.Player;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.ui.PlayerView;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.liskovsoft.mediaserviceinterfaces.MediaItemService;
import com.liskovsoft.mediaserviceinterfaces.ServiceManager;
import com.liskovsoft.mediaserviceinterfaces.data.MediaItemFormatInfo;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.youtubeapi.service.YouTubeServiceManager;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class InlineFeedPreviewController extends RecyclerView.OnScrollListener {
    private final Context context;
    private final RecyclerView recyclerView;
    private final VideoCardAdapter adapter;
    private ExoPlayer player;
    private PlayerView playerView;
    private int activePos = -1;
    private String activeVideoId = null;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private Runnable pendingPlayTask;

    public InlineFeedPreviewController(Context context, RecyclerView recyclerView, VideoCardAdapter adapter) {
        this.context = context.getApplicationContext();
        this.recyclerView = recyclerView;
        this.adapter = adapter;
        initPlayer();
    }

    private void initPlayer() {
        player = new ExoPlayer.Builder(context).build();
        player.setVolume(0f);
        player.setRepeatMode(Player.REPEAT_MODE_ONE);
        playerView = new PlayerView(context);
        playerView.setUseController(false);
        playerView.setPlayer(player);
    }

    @Override
    public void onScrollStateChanged(@NonNull RecyclerView rv, int newState) {
        if (newState == RecyclerView.SCROLL_STATE_IDLE) {
            scheduleTopVisiblePreview();
        } else if (newState == RecyclerView.SCROLL_STATE_DRAGGING) {
            cancelPending();
            stopPreview();
        }
    }

    @Override
    public void onScrolled(@NonNull RecyclerView rv, int dx, int dy) {
        if (activePos != -1) {
            RecyclerView.ViewHolder vh = rv.findViewHolderForAdapterPosition(activePos);
            if (vh == null || vh.itemView.getBottom() < vh.itemView.getHeight() / 2 || vh.itemView.getTop() < -vh.itemView.getHeight() / 2) {
                stopPreview();
            }
        }
    }

    public void scheduleTopVisiblePreview() {
        cancelPending();
        pendingPlayTask = this::playTopVisible;
        mainHandler.postDelayed(pendingPlayTask, 450);
    }

    private void cancelPending() {
        if (pendingPlayTask != null) {
            mainHandler.removeCallbacks(pendingPlayTask);
            pendingPlayTask = null;
        }
    }

    private void playTopVisible() {
        if (!(recyclerView.getLayoutManager() instanceof LinearLayoutManager)) return;
        LinearLayoutManager lm = (LinearLayoutManager) recyclerView.getLayoutManager();
        int pos = lm.findFirstCompletelyVisibleItemPosition();
        if (pos == RecyclerView.NO_POSITION) pos = lm.findFirstVisibleItemPosition();
        if (pos == RecyclerView.NO_POSITION || pos >= adapter.getItemCount()) return;
        if (pos == activePos) return;

        Video video = adapter.getCurrentList().get(pos);
        if (video == null || video.videoId == null || video.isChannel() || video.isLive) return;

        RecyclerView.ViewHolder vh = recyclerView.findViewHolderForAdapterPosition(pos);
        if (vh == null || !(vh.itemView instanceof ViewGroup)) return;

        stopPreview();
        activePos = pos;
        activeVideoId = video.videoId;
        final String targetId = video.videoId;
        final ViewGroup cardRoot = (ViewGroup) vh.itemView;

        executor.execute(() -> {
            try {
                ServiceManager service = YouTubeServiceManager.instance();
                MediaItemService itemService = service.getMediaItemService();
                MediaItemFormatInfo info = itemService.getFormatInfo(targetId);
                if (info == null) return;
                String streamUrl = null;
                List<String> urls = info.createUrlList();
                if (urls != null && !urls.isEmpty()) {
                    streamUrl = urls.get(urls.size() - 1);
                }
                if (streamUrl == null) return;
                final String playUrl = streamUrl;
                mainHandler.post(() -> {
                    if (!targetId.equals(activeVideoId) || player == null) return;
                    attachPlayerToCard(cardRoot);
                    player.setMediaItem(MediaItem.fromUri(Uri.parse(playUrl)));
                    player.prepare();
                    player.play();
                });
            } catch (Throwable ignored) {}
        });
    }

    private void attachPlayerToCard(ViewGroup cardRoot) {
        if (playerView.getParent() != null) {
            ((ViewGroup) playerView.getParent()).removeView(playerView);
        }
        View targetContainer = cardRoot;
        int thumbHeight = (int) (cardRoot.getWidth() * 9f / 16f);
        if (thumbHeight <= 0) thumbHeight = 540;

        if (cardRoot.getChildCount() > 0 && cardRoot.getChildAt(0) instanceof ViewGroup) {
            ViewGroup firstChild = (ViewGroup) cardRoot.getChildAt(0);
            if (firstChild.getChildCount() > 0 && firstChild.getChildAt(0) instanceof FrameLayout) {
                targetContainer = firstChild.getChildAt(0);
                thumbHeight = ViewGroup.LayoutParams.MATCH_PARENT;
            }
        }
        if (targetContainer instanceof ViewGroup) {
            ((ViewGroup) targetContainer).addView(playerView,
                    new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, thumbHeight));
        }
    }

    public void stopPreview() {
        activeVideoId = null;
        activePos = -1;
        if (player != null) {
            try {
                player.stop();
                player.clearMediaItems();
            } catch (Throwable ignored) {}
        }
        if (playerView != null && playerView.getParent() != null) {
            ((ViewGroup) playerView.getParent()).removeView(playerView);
        }
    }

    public void release() {
        cancelPending();
        stopPreview();
        executor.shutdownNow();
        if (player != null) {
            player.release();
            player = null;
        }
    }
}
