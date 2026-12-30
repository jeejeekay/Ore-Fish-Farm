#!/usr/bin/env bash
# Walks a real client's camera round tanks and pipes (GlassDemo), once as it is and once with each performance mod
# listed in .github/perf-mods.txt. Small pictures go to glass/<name>/ on the ci-out branch.
sudo apt-get update -qq > /dev/null 2>&1
sudo apt-get install -y -qq xvfb libgl1-mesa-dri libglx-mesa0 libopenal1 imagemagick > /dev/null 2>&1
export LIBGL_ALWAYS_SOFTWARE=1 GALLIUM_DRIVER=llvmpipe MESA_GL_VERSION_OVERRIDE=4.6 MESA_GLSL_VERSION_OVERRIDE=460
bad=0
one() { # name, mods (comma separated slug:version)
  local name=$1 mods=$2 perf=()
  rm -rf run/demo; mkdir -p run/demo/saves run/demo/mods "$OUT/glass/$name"
  printf '%s\n' onboardAccessibility:false skipMultiplayerWarning:true tutorialStep:none narrator:0 soundCategory_master:0.0 \
    guiScale:2 renderDistance:3 simulationDistance:5 maxFps:120 fullscreen:false pauseOnLostFocus:false bobView:false \
    renderClouds:\"false\" particles:2 enableVsync:false > run/demo/options.txt
  mkdir -p run/demo/config; printf "enableB3DValidationLayer = false\n[client]\nenableB3DValidationLayer = false\n" > run/demo/config/neoforge-client.toml # a check of NeoForge for developers that Sodium does not survive
  cp -r run/selftest/world run/demo/saves/demo; rm -f run/demo/saves/demo/session.lock
  if [ -n "$mods" ]; then
    if [ "$LOADER" = neoforge ]; then # runs on Mojang's names, so the released jar goes in as it is
      for m in ${mods//,/ }; do s=${m%%:*}; v=${m#*:}; u=${v//+/%2B}; curl -sSfL -o "run/demo/mods/$s.jar" "https://api.modrinth.com/maven/maven/modrinth/$s/$u/$s-$u.jar" || echo "::error::no $m"; done
    else perf=("-Pperf=$mods"); fi
  fi
  timeout 900 xvfb-run -a -s "-screen 0 854x480x24 +extension GLX +render" ./gradlew runDemoClient -Pdemo=glass "${perf[@]}" --console=plain > "$RUNNER_TEMP/glass.log" 2>&1 < /dev/null
  echo "$name: client exit code $?"
  tail -120 "$RUNNER_TEMP/glass.log" > "$OUT/glass/$name/run.log"
  grep -niE "sodium|embeddium|indium|Exception|ERROR|FATAL|Caused by" "$RUNNER_TEMP/glass.log" | cut -c1-300 | head -120 > "$OUT/glass/$name/notable.log"
  cp run/demo/crash-reports/* "$OUT/glass/$name/" 2>/dev/null
  cp run/demo/demo.txt "$OUT/glass/$name/" 2>/dev/null
  ls run/demo/screenshots/*.png > /dev/null 2>&1 && mogrify -path "$OUT/glass/$name" -format jpg -resize 512x -quality 82 run/demo/screenshots/*.png
  grep "RESULT\|FAIL" run/demo/demo.txt || echo "no result"
  grep -q "^RESULT PASS" run/demo/demo.txt || bad=1
}
one plain ""
while read -r loader name mods; do [ "$loader" = "$LOADER" ] && one "$name" "$mods"; done < ../.github/perf-mods.txt
exit $bad
