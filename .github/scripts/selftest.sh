#!/usr/bin/env bash
# Starts a dedicated server with the mod (from this loader project's folder). src/selftest runs its checks on the
# first server tick, writes run/selftest/selftest.txt and stops the server.
mkdir -p run/selftest
echo "eula=true" > run/selftest/eula.txt
cat > run/selftest/server.properties <<'P'
level-type=minecraft\:flat
generate-structures=false
online-mode=false
max-tick-time=-1
spawn-protection=0
P
timeout 900 ./gradlew runSelftestServer -Pselftest --console=plain > "$RUNNER_TEMP/selftest-run.log" 2>&1
echo "gradle exit code $?"
tail -200 "$RUNNER_TEMP/selftest-run.log" > "$OUT/selftest-run.log"
grep -nE "orefishfarm|Exception|ERROR|FATAL|Caused by|Mixin|\[selftest\]" "$RUNNER_TEMP/selftest-run.log" | head -300 > "$OUT/selftest-notable.log"
[ -f run/selftest/logs/latest.log ] && tail -400 run/selftest/logs/latest.log > "$OUT/selftest-latest.log"
[ -f run/selftest/config/orefishfarm-common.toml ] && cp run/selftest/config/orefishfarm-common.toml "$OUT/"
if [ ! -f run/selftest/selftest.txt ]; then
  echo "::error title=self-test::the server never got as far as the checks (see ci-out: selftest-run.log)"
  exit 1
fi
cp run/selftest/selftest.txt "$OUT/selftest.txt"
cat run/selftest/selftest.txt
if grep -q "^RESULT PASS" run/selftest/selftest.txt; then
  echo "::notice title=self-test::$(grep -c '^PASS' run/selftest/selftest.txt) checks passed"
else
  echo "::error title=self-test::$(grep '^FAIL' run/selftest/selftest.txt | head -20 | sed 's/%/%25/g' | awk '{printf "%s%%0A", $0}')"
  exit 1
fi
