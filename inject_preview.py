import os, re, glob

# 1. Find all Java/Kotlin files containing RecyclerView or Video Card ViewHolders
target_files =
for root, _, files in os.walk("."):
    if any(skip in root for skip in [".git", "build", ".gradle", "androidTest", "test"]):
        continue
    for f in files:
        if f.endswith((".java", ".kt")):
            path = os.path.join(root, f)
            with open(path, "r", encoding="utf-8", errors="ignore") as file:
                content = file.read()
            if ("RecyclerView" in content or "LazyColumn" in content) and any(
                w in content.lower() for w in ["video", "feed", "home", "thumbnail", "browse"]
            ):
                target_files.append((path, content))

print("=== FOUND UI FEED FILES ===")
for p, _ in target_files:
    print(" ->", p)

# 2. Check if app uses Jetpack Compose (LazyColumn) or XML RecyclerView
uses_compose = any("LazyColumn" in c for _, c in target_files)
print("Uses Jetpack Compose:", uses_compose)

# 3. Inspect Video model & Player engine calls so we can hook the exact stream URL
for root, _, files in os.walk("."):
    if any(skip in root for skip in [".git", "build", ".gradle"]):
        continue
    for f in files:
        if f.endswith((".java", ".kt")) and any(k in f.lower() for k in ["home", "feed", "browse", "card", "item", "grid"]):
            p = os.path.join(root, f)
            print("UI Candidate:", p)
