#!/usr/bin/env bash
# Pushes $OUT (build logs, the jar) to the branch ci-out/<branch>-<loader>, replacing what was there, so the
# results can be read without the Actions tab (Claude reads them with git).
set -e
cd "$OUT"
echo "commit $GITHUB_SHA  branch $GITHUB_REF_NAME  loader $LOADER  run $GITHUB_RUN_ID  $(date -u +%FT%TZ)" > run.txt
git init -q
git checkout -q -b out
git add -A
git -c user.name="github-actions" -c user.email="github-actions@users.noreply.github.com" commit -qm "Build results for $GITHUB_REF_NAME $LOADER ($GITHUB_SHA)"
git push -q -f "https://x-access-token:${GITHUB_TOKEN}@github.com/${GITHUB_REPOSITORY}.git" "out:refs/heads/ci-out/${GITHUB_REF_NAME//\//-}-${LOADER}"
echo "pushed to ci-out/${GITHUB_REF_NAME//\//-}-${LOADER}"
