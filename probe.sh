OUT=$RUNNER_TEMP/out; mkdir -p $OUT; T=$PWD; cd p/$V; chmod +x gradlew
./gradlew createMinecraftArtifacts --console=plain > $OUT/log.txt 2>&1; tail -5 $OUT/log.txt
find build -name "*.jar" >> $OUT/log.txt
jar=$(find build -name "*.jar" | grep -v -i "source\|resource\|client-extra" | xargs ls -S | head -1); echo "using $jar" >> $OUT/log.txt
unzip -Z1 $jar | grep "\.class$" | grep -E "^(net/minecraft|com/mojang/blaze3d|com/mojang/math)/" | sed 's/\.class$//' > $OUT/names.txt
pat="$(paste -sd'|' $T/extra.txt)|$(paste -sd'|' $T/used.txt)"
grep -E "/($pat)(\\\$[A-Za-z][A-Za-z0-9]*)*$" $OUT/names.txt | grep -v "/gametest/\|/data/\|/datafix/\|/server/dedicated\|/realms/\|/advancements/critereon" | tr / . > $OUT/list.txt; wc -l $OUT/list.txt
xargs -a $OUT/list.txt -n 200 javap -p -cp $jar > $OUT/api.txt 2>>$OUT/log.txt
gzip $OUT/api.txt
for m in $(echo $V $(grep -o "[0-9.]*" <<< "$V") | tr ' ' '\n' | sort -u) 26.1.2 26.4.1; do for l in neoforge-api fabric-api; do echo "== jei-$m-$l"; curl -s https://maven.blamejared.com/mezz/jei/jei-$m-$l/maven-metadata.xml | grep "<version>" | tail -4; done; done > $OUT/jei.txt
echo "== energy" >> $OUT/jei.txt; curl -s https://maven.fabricmc.net/teamreborn/energy/maven-metadata.xml | grep "<version>" >> $OUT/jei.txt
cd $OUT; git init -q; git checkout -q -b out; git add -A; git -c user.name=ci -c user.email=ci@users.noreply.github.com commit -qm "lookup $V"; git push -q -f "https://x-access-token:${GITHUB_TOKEN}@github.com/${GITHUB_REPOSITORY}.git" "out:refs/heads/ci-out/probe-$V"
