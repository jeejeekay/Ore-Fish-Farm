OUT=$RUNNER_TEMP/out; mkdir -p $OUT; T=$PWD; cd p/$V; chmod +x gradlew
./gradlew createMinecraftArtifacts --console=plain > $OUT/log.txt 2>&1; tail -5 $OUT/log.txt
find build -name "*.jar" >> $OUT/log.txt
jar=$(find build -name "*.jar" | grep -v -i "source\|resource\|client-extra" | xargs ls -S | head -1); echo "using $jar" >> $OUT/log.txt
unzip -Z1 $jar | grep "\.class$" | grep -E "^(net/minecraft|com/mojang/blaze3d|com/mojang/math)/" | sed 's/\.class$//' > $OUT/names.txt
pat="$(paste -sd'|' $T/extra.txt)|$(paste -sd'|' $T/used.txt)"
grep -v "/gametest/\|/datafix/\|/realms/" $OUT/names.txt | tr / . > $OUT/list.txt; wc -l $OUT/list.txt
xargs -a $OUT/list.txt -n 200 javap -p -cp $jar > $OUT/api.txt 2>>$OUT/log.txt
gzip $OUT/api.txt
javap -p -c -cp $jar net.minecraft.world.entity.Entity net.minecraft.world.entity.EntityFluidInteraction net.minecraft.client.gui.screens.inventory.AbstractContainerScreen net.minecraft.client.renderer.entity.EntityRenderers 'net.minecraft.client.gui.GuiGraphicsExtractor' > $OUT/code.txt; gzip $OUT/code.txt
for j in $(find build ~/.gradle -name "*.jar" -size +3M | grep -i "minecraft\|client\|vanilla"); do unzip -l $j "data/minecraft/recipe/bucket.json" >/dev/null 2>&1 && { mkdir -p $OUT/data; unzip -q -o $j "data/minecraft/recipe/b*" "data/minecraft/recipe/c*" "data/minecraft/loot_table/gameplay/*" "data/minecraft/loot_table/blocks/s*" "data/minecraft/tags/block/*" "data/minecraft/tags/item/*" "assets/minecraft/items/b*" "assets/minecraft/items/f*" "assets/minecraft/items/s*" -d $OUT/data; break; }; done
for m in $(echo $V $(grep -o "[0-9.]*" <<< "$V") | tr ' ' '\n' | sort -u) 26.1.2 26.4.1; do for l in neoforge-api fabric-api; do echo "== jei-$m-$l"; curl -s https://maven.blamejared.com/mezz/jei/jei-$m-$l/maven-metadata.xml | grep "<version>" | tail -4; done; done > $OUT/jei.txt
echo "== energy" >> $OUT/jei.txt; curl -s https://maven.fabricmc.net/teamreborn/energy/maven-metadata.xml | grep "<version>" >> $OUT/jei.txt
cd $OUT; git init -q; git checkout -q -b out; git add -A; git -c user.name=ci -c user.email=ci@users.noreply.github.com commit -qm "lookup $V"; git push -q -f "https://x-access-token:${GITHUB_TOKEN}@github.com/${GITHUB_REPOSITORY}.git" "out:refs/heads/ci-out/probe-$V"
