#!/usr/bin/env python3
"""Apply reviewed modifications to the pinned MIT-licensed SmartTube source."""
from pathlib import Path
import shutil, subprocess, sys
HERE=Path(__file__).resolve().parent
root=Path(sys.argv[1]).resolve()
expected="a4e27f4b4b3883a6a0ecb91528cf3b899584708a"
actual=subprocess.check_output(["git","-C",str(root),"rev-parse","HEAD"],text=True).strip()
assert actual==expected, f"Unexpected upstream revision: {actual}"
def change(path, old, new):
    p=root/path
    s=p.read_text(encoding="utf-8")
    assert s.count(old)==1, f"Unexpected upstream contents: {path}, occurrences={s.count(old)}"
    p.write_text(s.replace(old,new),encoding="utf-8")
for f in ("main","ststable"):
    change(f"smarttubetv/src/{f}/res/values/strings.xml",
        '<string translatable="false" name="app_name"><![CDATA[SmartTube]]></string>',
        '<string translatable="false" name="app_name"><![CDATA[YouTube]]></string>')
m=root/"smarttubetv/src/main/AndroidManifest.xml"
s=m.read_text()
assert "@mipmap/app_banner" in s, "Unexpected banner reference"
m.write_text(s.replace("@mipmap/app_banner","@drawable/firetv_custom_banner").replace("@mipmap/app_icon_alt","@drawable/firetv_custom_banner").replace("@mipmap/app_icon","@drawable/firetv_custom_banner"))
p=root/"smarttubetv/src/main/res/drawable-nodpi/firetv_custom_banner.png"
p.parent.mkdir(parents=True,exist_ok=True)
shutil.copyfile(HERE/"banner.png",p)
pref="common/src/main/java/com/liskovsoft/smartyoutubetv2/common/prefs/SponsorBlockData.java"
change(pref,"mIgnoredDurationMs = Helpers.parseLong(split, 11, 5_000);","mIgnoredDurationMs = Helpers.parseLong(split, 11, 0);")
change(pref,'''if (SponsorSegment.CATEGORY_FILLER.equals(segmentCategory)) {
                    mActions.add(SegmentAction.from(segmentCategory, ACTION_DO_NOTHING));
                } else {
                    mActions.add(SegmentAction.from(segmentCategory, ACTION_SKIP_WITH_TOAST));
                }''',
'''if (SponsorSegment.CATEGORY_SPONSOR.equals(segmentCategory) ||
                        SponsorSegment.CATEGORY_SELF_PROMO.equals(segmentCategory)) {
                    mActions.add(SegmentAction.from(segmentCategory, ACTION_SKIP_ONLY));
                } else {
                    mActions.add(SegmentAction.from(segmentCategory, ACTION_DO_NOTHING));
                }''')
change("exoplayer-amzn-2.10.6/library/core/src/main/java/com/google/android/exoplayer2/DefaultLoadControl.java",
       "public static final int DEFAULT_BUFFER_FOR_PLAYBACK_MS = 2500;",
       "public static final int DEFAULT_BUFFER_FOR_PLAYBACK_MS = 1500;")
# The actual player initializer explicitly overrides the default load control, so change its real threshold too.
change("common/src/main/java/com/liskovsoft/smartyoutubetv2/common/exoplayer/other/ExoPlayerInitializer.java",
       "int bufferForPlaybackMs = 2_500;", "int bufferForPlaybackMs = 1_500;")
# Preserve the existing 30-second medium buffer, 5-second rebuffer and hardware-based 4K selection.
change("smarttubetv/build.gradle", 'versionCode 2497', 'versionCode 2498')
change("smarttubetv/build.gradle", 'versionName "33.07"', 'versionName "33.07-firetv.2"')
print("SmartTube patch applied (launcher, sponsor defaults, initial buffering threshold).")
