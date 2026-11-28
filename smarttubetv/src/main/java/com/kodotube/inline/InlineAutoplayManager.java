package com.kodotube.inline;

import android.content.Context;
import android.net.Uri;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import androidx.annotation.NonNull;
import androidx.media3.common.MediaItem;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.ui.PlayerView;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

public class InlineAutoplayManager extends RecyclerView.OnScrollListener {
    private ExoPlayer player;
    private PlayerView playerView;
    private int currentPlayingPos = -1;

    public InlineAutoplayManager(Context context) {
        player = new ExoPlayer.Builder(context).build();
        player.setVolume(0f);
        playerView = new PlayerView(context);
        playerView.setUseController(false);
        playerView.setPlayer(player);
    }

    @Override
    public void onScrollStateChanged(@NonNull RecyclerView recyclerView, int newState) {
        if (newState == RecyclerView.SCROLL_STATE_IDLE) {
            playTopVisibleItem(recyclerView);
        } else if (newState == RecyclerView.SCROLL_STATE_DRAGGING) {
            stopPlayback();
        }
    }

    private void playTopVisibleItem(RecyclerView rv) {
        if (!(rv.getLayoutManager() instanceof LinearLayoutManager)) return;
        LinearLayoutManager lm = (LinearLayoutManager) rv.getLayoutManager();
        int pos = lm.findFirstCompletelyVisibleItemPosition();
        if (pos == RecyclerView.NO_POSITION) pos = lm.findFirstVisibleItemPosition();
        if (pos == currentPlayingPos || pos == RecyclerView.NO_POSITION) return;

        RecyclerView.ViewHolder vh = rv.findViewHolderForAdapterPosition(pos);
        if (vh != null && vh.itemView instanceof ViewGroup) {
            Object tag = vh.itemView.getTag();
            if (tag instanceof String && ((String) tag).startsWith("http")) {
                stopPlayback();
                currentPlayingPos = pos;
                ViewGroup container = (ViewGroup) vh.itemView;
                if (playerView.getParent() != null) {
                    ((ViewGroup) playerView.getParent()).removeView(playerView);
                }
                container.addView(playerView, new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, 500));
                player.setMediaItem(MediaItem.fromUri(Uri.parse((String) tag)));
                player.prepare();
                player.play();
            }
        }
    }

    public void stopPlayback() {
        if (player != null) {
            player.stop();
            player.clearMediaItems();
        }
        if (playerView != null && playerView.getParent() != null) {
            ((ViewGroup) playerView.getParent()).removeView(playerView);
        }
        currentPlayingPos = -1;
    }

    public void release() {
        stopPlayback();
        if (player != null) {
            player.release();
            player = null;
        }
    }
}
