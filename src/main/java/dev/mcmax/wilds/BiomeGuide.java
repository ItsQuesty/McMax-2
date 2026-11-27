package dev.mcmax.wilds;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.text.ClickEvent;
import net.minecraft.text.HoverEvent;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

final class BiomeGuide {
    private BiomeGuide() {}

    static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher,access,environment)->{
            Map<String,List<BiomeAtlas.Palette>> families=ContinentalSource.ATLAS.entries.values().stream()
                .collect(java.util.stream.Collectors.groupingBy(p->p.group().equals("grass")?"plains":p.group(),
                    LinkedHashMap::new,java.util.stream.Collectors.toList()));
            LiteralArgumentBuilder<ServerCommandSource> guide=CommandManager.literal("biomes");
            guide.executes(context->{
                var menu=Text.literal("Biome field guide · select a region\n");
                menu.append(link("Underfoot","/mcmax biomes here",false)).append("\n");
                for(String family:families.keySet()) {
                    menu.append(link(family,"/mcmax biomes "+family,false)).append("  ");
                }
                context.getSource().sendFeedback(()->menu,false);
                return families.size();
            });
            guide.then(CommandManager.literal("here").executes(context->{
                var source=context.getSource();
                var pos=net.minecraft.util.math.BlockPos.ofFloored(source.getPosition());
                var biome=source.getWorld().getBiome(pos).getKey().orElseThrow().getValue();
                var name=Text.translatable("biome."+biome.getNamespace()+"."+biome.getPath());
                if(biome.getNamespace().equals("mcmax2"))
                    name.formatted(Formatting.GOLD).append(Text.literal("\n").append(
                        Text.translatable("field_note.mcmax2."+biome.getPath())).formatted(Formatting.WHITE));
                if(source.getWorld().getChunkManager().getChunkGenerator().getBiomeSource() instanceof ContinentalSource land) {
                    int scale=com.github.xandergos.terraindiffusionmc.world.WorldScaleManager.getCurrentScale();
                    name.append(Text.literal(String.format("\nWorld Scale %d (%.0f m/block) · Y=%d",
                        scale, land.metersPerBlock(), pos.getY())).formatted(Formatting.GRAY));
                }
                source.sendFeedback(()->name,false);
                return 1;
            }));
            families.forEach((family,entries)->guide.then(CommandManager.literal(family).executes(context->{
                var source=context.getSource();
                var terrain=source.getWorld().getChunkManager().getChunkGenerator().getBiomeSource();
                boolean atlas=terrain instanceof FieldAtlas;
                boolean permitted=source.hasPermissionLevel(2);
                boolean locate=permitted && terrain instanceof ContinentalSource;
                var menu=Text.literal(atlas ? (permitted?"Select a biome to visit its plot.\n":"Field plot centers (X, Z)\n")
                    : locate?"Select a biome to prepare its locate command.\n":"Biomes in this region\n");
                if(locate && family.equals("plains"))
                    menu.append(link("Nearest open plain","/locate biome #mcmax2:open_plains",true)).append("\n");
                for(var entry:entries) {
                    String label=entry.id().replace('_',' ');
                    if(terrain instanceof FieldAtlas field && !permitted) {
                        var center=field.center(entry.id());
                        menu.append(label+" ("+center.getX()+", "+center.getZ()+")\n");
                    } else if(atlas || locate)
                        menu.append(link(label,atlas?"/mcmax visit "+entry.id():"/locate biome mcmax2:"+entry.id(),!atlas)).append("  ");
                    else menu.append(label+"  ");
                }
                context.getSource().sendFeedback(()->menu,false);
                return entries.size();
            })));
            var visit=CommandManager.literal("visit").requires(s->s.hasPermissionLevel(2));
            for(String id:ContinentalSource.ATLAS.entries.keySet())visit.then(CommandManager.literal(id).executes(context->{
                var src=context.getSource();
                var player=src.getPlayerOrThrow();
                var world=src.getWorld();
                if(!(world.getChunkManager().getChunkGenerator().getBiomeSource() instanceof FieldAtlas atlas)) {
                    src.sendError(Text.literal("Visit opens a Biome Field Atlas plot. In Continents, use /mcmax biomes to find a natural site."));
                    return 0;
                }
                var center=atlas.center(id);
                int x=center.getX(),z=center.getZ();
                world.getChunk(x>>4,z>>4);
                int y=world.getTopY(net.minecraft.world.Heightmap.Type.WORLD_SURFACE,x,z);
                if(!player.isCreative() && !player.isSpectator() &&
                    !world.getFluidState(new net.minecraft.util.math.BlockPos(x,y-1,z)).isEmpty()) {
                    x+=FieldAtlas.SIZE/2-2;
                    world.getChunk(x>>4,z>>4);
                    y=world.getTopY(net.minecraft.world.Heightmap.Type.WORLD_SURFACE,x,z);
                }
                player.teleport(world,x+.5,y+.1,z+.5,90,6);
                src.sendFeedback(()->Text.literal("Field plot · "+id.replace('_',' ')),false);
                return 1;
            }));
            dispatcher.register(CommandManager.literal("mcmax").then(guide).then(visit));
        });
    }
    private static Text link(String name,String command,boolean suggest) {
        return Text.literal(name).styled(style->style.withColor(Formatting.GREEN).withUnderline(true)
            .withClickEvent(new ClickEvent(suggest?ClickEvent.Action.SUGGEST_COMMAND:ClickEvent.Action.RUN_COMMAND,command))
            .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,Text.literal(command))));
    }
}
