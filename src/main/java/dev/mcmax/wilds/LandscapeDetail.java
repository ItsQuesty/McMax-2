package dev.mcmax.wilds;

import java.util.Set;
import net.minecraft.block.*;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.util.math.*;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.StructureWorldAccess;
import net.minecraft.world.Heightmap;
import net.minecraft.world.gen.feature.*;
import net.minecraft.world.gen.feature.util.FeatureContext;

/** Silhouettes use ordinary full blocks so the same forms survive distant mesh simplification. */
public final class LandscapeDetail extends Feature<DefaultFeatureConfig> {
    private static final Set<String> BANK_MOTIFS=Set.of("reeds","alder","driftwood","ferns","scree","moraine");
    public LandscapeDetail() { super(DefaultFeatureConfig.CODEC); }
    @Override public boolean generate(FeatureContext<DefaultFeatureConfig> context) {
        StructureWorldAccess w=context.getWorld();
        BlockPos at=context.getOrigin();
        Random r=context.getRandom();
        var source=context.getGenerator().getBiomeSource();
        BiomeAtlas.Palette p;
        double trees=.45;
        if(source instanceof ContinentalSource land) {
            var column=land.column(at.getX(),at.getZ());
            p=column.palette();
            trees=column.treeCover();
        }
        else if(source instanceof FieldAtlas field) {
            p=field.palette(at.getX(),at.getZ());
            if(p.group().equals("transition"))trees=field.treeCover(at.getX(),at.getZ());
        }
        else if(source instanceof WaterDemoSource demo) {
            p=demo.palette(at.getX(),at.getZ());
        }
        else return false;
        String motif=p.motif();
        double patch=dev.mcmax.water.Field.noise(w.getSeed()+117,at.getX(),at.getZ(),44);
        if(w.getFluidState(at.down()).isIn(FluidTags.WATER)) {
            if(p.group().equals("lake") || p.group().equals("river") || p.group().equals("stream") || p.group().equals("marsh")) {
                boolean env = freshwaterHabitat(w,at,r,p,patch);
                if(env && r.nextInt(3)!=0) return true;
            }
            if(motif.equals("pelagic")) return deepPelagic(w,at,r,patch);
            if(motif.equals("seamount")) return sunkenSeamount(w,at,r,patch);
            if(motif.equals("abyss")) return abyssalTrench(w,at,r,patch);
            if(motif.equals("vents")) return hydrothermalVentField(w,at,r,patch);
            if(motif.equals("shelf"))return false; // The habitat patch supplies the sparse deep-water plants.
            if(motif.equals("iceberg")) return patch>.52 && r.nextInt(3)==0 && iceberg(w,at,r);
            if(motif.equals("reef") || motif.equals("coral")) {
                BlockPos bed=w.getTopPosition(Heightmap.Type.OCEAN_FLOOR_WG,at).down();
                if(at.getY()-bed.getY()<3 || at.getY()-bed.getY()>30) return false;
                if(p.id().equals("seagrass_lagoon") || p.id().equals("kelp_shelf") && patch>.31) {
                    boolean grown=false;
                    for(int i=0;i<9;i++){
                        BlockPos shoot=w.getTopPosition(Heightmap.Type.OCEAN_FLOOR_WG,bed.add(r.nextInt(9)-4,0,r.nextInt(9)-4));
                        if(!w.getBlockState(shoot).isOf(Blocks.WATER)) continue;
                        if(p.id().equals("kelp_shelf") && r.nextInt(3)==0) {
                            int limit=Math.min(at.getY()-shoot.getY()-1,2+r.nextInt(6));
                            int height=0;
                            while(height<limit && w.getBlockState(shoot.up(height)).isOf(Blocks.WATER))height++;
                            if(height==0 || !Blocks.KELP.getDefaultState().canPlaceAt(w,shoot)) continue;
                            for(int y=0;y<height;y++)
                                grown|=place(w,shoot.up(y),(y==height-1?Blocks.KELP:Blocks.KELP_PLANT).getDefaultState(),true);
                        } else if(r.nextInt(4)==0 && WildPlant.SEA_LETTUCE.getDefaultState().canPlaceAt(w,shoot))
                            grown|=place(w,shoot,WildPlant.SEA_LETTUCE.getDefaultState(),true);
                        else if(Blocks.SEAGRASS.getDefaultState().canPlaceAt(w,shoot))
                            grown|=place(w,shoot,Blocks.SEAGRASS.getDefaultState(),true);
                    }
                    return grown;
                }
                Block[] coralBlocks = {
                    Blocks.BRAIN_CORAL_BLOCK, Blocks.BUBBLE_CORAL_BLOCK, Blocks.TUBE_CORAL_BLOCK,
                    Blocks.FIRE_CORAL_BLOCK, Blocks.HORN_CORAL_BLOCK
                };
                Block[] coralFans = {
                    Blocks.BRAIN_CORAL_FAN, Blocks.BUBBLE_CORAL_FAN, Blocks.TUBE_CORAL_FAN,
                    Blocks.FIRE_CORAL_FAN, Blocks.HORN_CORAL_FAN
                };
                int pick = r.nextInt(coralBlocks.length);
                Block material = motif.equals("coral") ? coralBlocks[pick] : Blocks.TUFF;
                boolean reef = outcrop(w, bed.up(), r, material.getDefaultState(), 2 + r.nextInt(3), 2 + (motif.equals("coral") ? r.nextInt(2) : 0), true);
                if (motif.equals("coral")) {
                    // Multi-species layered coral garden: secondary coral lobes, fans, sponges & glowing sea pickles.
                    int pick2 = (pick + 1 + r.nextInt(coralBlocks.length - 1)) % coralBlocks.length;
                    Direction axis = Direction.Type.HORIZONTAL.random(r);
                    for (int i = 1; i <= 3; i++) {
                        BlockPos toe = w.getTopPosition(Heightmap.Type.OCEAN_FLOOR_WG, bed.offset(axis, i * 2).offset(axis.rotateYClockwise(), r.nextInt(3) - 1));
                        if (w.getFluidState(toe).isIn(FluidTags.WATER) && at.getY() - toe.getY() > 3) {
                            Block lobe = (i == 2) ? coralBlocks[pick2] : material;
                            reef |= outcrop(w, toe, r, lobe.getDefaultState(), 1 + r.nextInt(3), 1 + r.nextInt(2), true);
                        }
                    }
                    for (int i = 0; i < 12; i++) {
                        BlockPos top = w.getTopPosition(Heightmap.Type.OCEAN_FLOOR_WG, bed.add(r.nextInt(9) - 4, 0, r.nextInt(9) - 4));
                        if (!w.getBlockState(top).isOf(Blocks.WATER) || !w.getBlockState(top.up()).isOf(Blocks.WATER)) continue;
                        if (i < 2 && Blocks.SEA_PICKLE.getDefaultState().canPlaceAt(w, top)) {
                            reef |= place(w, top, Blocks.SEA_PICKLE.getDefaultState()
                                .with(SeaPickleBlock.PICKLES, 1 + r.nextInt(3))
                                .with(SeaPickleBlock.WATERLOGGED, true), true);
                        } else if (i == 2 && MarineBlocks.BRAIN_SPONGE.getDefaultState().canPlaceAt(w, top)) {
                            reef |= place(w, top, MarineBlocks.BRAIN_SPONGE.getDefaultState(), true);
                        } else if (i == 3 && MarineBlocks.STARFISH_CLUSTER.getDefaultState().canPlaceAt(w, top)) {
                            reef |= place(w, top, MarineBlocks.STARFISH_CLUSTER.getDefaultState(), true);
                        } else {
                            Block fan = coralFans[(i & 1) == 0 ? pick : pick2];
                            if (fan.getDefaultState().canPlaceAt(w, top)) reef |= place(w, top, fan.getDefaultState(), true);
                        }
                    }
                }
                return reef;
            }
            if(!BANK_MOTIFS.contains(motif)) return false;
            if(motif.equals("reeds") && r.nextInt(4)==0) {
                var pad = r.nextBoolean() ? WildPlant.WATER_LOTUS.getDefaultState() : Blocks.LILY_PAD.getDefaultState();
                if(pad.canPlaceAt(w,at)) return place(w,at,pad,false);
            }
            at=bank(w,at,r);
            if(at==null) return false;
        }
        BlockState ground=w.getBlockState(at.down());
        if(ground.getBlock() instanceof LeavesBlock ||
            !(ground.isSolidBlock(w,at.down()) || ground.isOf(Blocks.MUD))) return false;
        if(p.group().equals("transition")) {
            if(motif.equals("carr"))
                return patch>.69 && r.nextInt(4)==0?tree(w,at,r,"alder"):meadow(w,at,r,"marigold");
            if(r.nextDouble()<trees*.56 && patch>.32) {
                String form=switch(motif) {case "wood_edge" -> "aspen"; case "treeline" -> "krummholz"; default -> "pine";};
                return tree(w,at,r,form);
            }
            if(motif.equals("treeline") && patch<.58)return false;
            return meadow(w,at,r,switch(motif) {
                case "wood_edge" -> patch>.55?"bluebells":"downland";
                case "treeline" -> "saxifrage";
                default -> "fireweed";
            });
        }
        if(p.group().equals("grass")) return grassland(w,at,r,p.motif(),patch);
        if(p.id().equals("pandanus_strand")) return strandTree(w,at,r);
        if(p.id().equals("cotton_grass_mires")) return meadow(w,at,r,"cotton");
        if(p.id().equals("reindeer_lichen_tundra") && patch>.32) return meadow(w,at,r,"lichen");
        if(p.id().equals("wildflower_cirques") && patch<.48) return meadow(w,at,r,"alpine");
        if(p.id().equals("bamboo_gorges") && patch>.59 && r.nextInt(4)==0)
            return fallenTree(w,at,r,false);
        if(p.id().equals("tidal_mangrove")) return tree(w,at,r,"cypress");
        if(p.id().equals("black_spruce_bog") && patch<.53) return meadow(w,at,r,"lichen");
        if(p.id().equals("lichen_pine_barrens") && patch<.63) return meadow(w,at,r,"lichen");
        if(p.id().equals("amber_tamarack_fens") && patch<.50) return meadow(w,at,r,"cotton");
        if(p.id().equals("aspen_parkland") && patch<.51) return meadow(w,at,r,"downland");
        if(p.id().equals("cloud_forest") && patch<.44) return meadow(w,at,r,"cloud_ferns");
        if(p.id().equals("bamboo_gorges") && patch<.46) return meadow(w,at,r,"cloud_ferns");
        if(p.id().equals("white_salt_pans") && patch<.81) return false;
        if(p.id().equals("red_dune_sea")) {
            if(patch<.14 && r.nextInt(3)==0) {
                var cactus=WildBerryBush.PRICKLY_PEAR.ripeState(r);
                if(cactus.canPlaceAt(w,at)) return place(w,at,cactus,false);
            }
            if(patch<.18 && r.nextInt(3)==0) {
                var agave=WildPlant.DESERT_AGAVE.getDefaultState();
                if(agave.canPlaceAt(w,at)) return place(w,at,agave,false);
            }
            if(patch<.22 && r.nextInt(3)==0) {
                var bloom=WildPlant.DESERT_MARIGOLD.getDefaultState();
                if(bloom.canPlaceAt(w,at)) return place(w,at,bloom,false);
            }
            var bush=Blocks.DEAD_BUSH.getDefaultState();
            return patch<.27 && bush.canPlaceAt(w,at) && place(w,at,bush,false);
        }
        if(p.id().equals("granite_tors")) {
            if(ground.isOf(Blocks.MOSS_BLOCK) || ground.isOf(Blocks.COARSE_DIRT))
                return meadow(w,at,r,"heath");
            return patch>.46 && r.nextInt(3)!=0 && jointedTor(w,at,r);
        }
        if(p.id().equals("reed_fringe_lake") && patch<.25) return meadow(w,at,r,"oxbow");
        if(p.id().equals("fernwood_ravines") && patch>.72 && r.nextInt(4)==0) return fallenTree(w,at,r,false);
        if(patch<.34 && (motif.equals("larch") || motif.equals("beech") || motif.equals("aspen")))
            return meadow(w,at,r,motif.equals("beech")?"ferns":"flowers");
        if((p.group().equals("boreal") || p.group().equals("wood")) && patch>.58 && r.nextInt(8)==0)
            return fallenTree(w,at,r,p.group().equals("boreal") || p.id().equals("giant_redwood_groves"));
        // Natural mid-story woodland, rainforest, boreal & steppe shrubs (gives forests true 3-tier vertical ecology!)
        if((p.group().equals("wood") || p.group().equals("boreal") || p.group().equals("jungle")
            || p.id().equals("wood_pasture") || p.id().equals("fireweed_glades") || p.id().equals("mediterranean_maquis"))
            && patch>.34 && patch<.66 && r.nextInt(9)==0) {
            return understoryShrub(w,at,r,p);
        }
        // Cross-biome environmental landmarks: hollow mossy stumps, woodland springs, tidal rock pools, stone & ice arches.
        if((p.group().equals("wood") || p.group().equals("boreal") || p.group().equals("jungle")) && patch<.30 && r.nextInt(14)==0) {
            return hollowStump(w,at,r,p.group().equals("boreal") || p.id().equals("giant_redwood_groves"));
        }
        if((p.id().equals("fernwood_ravines") || p.id().equals("bluebell_oakwood") || p.id().equals("giant_redwood_groves") || p.id().equals("cloud_forest"))
            && patch>.44 && patch<.56 && r.nextInt(26)==0) {
            return woodlandSpring(w,at,r);
        }
        if((p.id().equals("stormwrack_strand") || p.id().equals("basalt_headlands") || p.id().equals("fjord_shingle"))
            && at.getY()<=66 && r.nextInt(10)==0) {
            return tidalPool(w,at,r);
        }
        if((p.id().equals("painted_canyonlands") || p.id().equals("sandstone_mesas") || p.id().equals("chalk_sea_cliffs")
            || p.id().equals("basalt_headlands") || p.id().equals("limestone_pinnacles")) && patch>.78 && r.nextInt(28)==0) {
            return stoneArch(w,at,r,p.rock(),p.group().equals("arid"));
        }
        if((p.id().equals("blue_ice_cirque") || p.id().equals("striated_glacier")) && patch>.76 && r.nextInt(24)==0) {
            return iceArch(w,at,r);
        }
        if((motif.equals("scree") || motif.equals("moraine")) && r.nextBoolean())
            return boulderFan(w,at,r,p.rock());
        if(motif.equals("karst") && patch<.57)
            return r.nextInt(4)==0 && outcrop(w,at,r,p.rock(),1+r.nextInt(3),2,false);
        return switch(motif) {
            case "spirepine","pine","larch","krummholz","beech","aspen","canopy","buttress","cypress","alder","acacia" ->
                tree(w,at,r,motif);
            case "redwood" -> patch<.30 ? meadow(w,at,r,"ferns") : giantRedwood(w,at,r);
            case "geyser" -> geyserBasin(w,at,r,patch);
            case "maquis" -> maquisGrove(w,at,r,patch);
            case "baobab" -> patch<.52 ? meadow(w,at,r,"steppe") : baobabTree(w,at,r);
            case "palm_oasis" -> palmOasis(w,at,r,patch);
            case "estuary" -> estuaryFlats(w,at,r,patch);
            case "hoodoo" -> hoodooSpire(w,at,r);
            case "butte" -> sandstoneButte(w,at,r);
            case "basalt" -> columnarBasalt(w,at,r);
            case "karst" -> karstPinnacle(w,at,r,p);
            case "serac","crevasse" -> glacialSerac(w,at,r,motif.equals("serac"));
            case "scree","moraine" -> erraticBoulder(w,at,r,p.rock());
            case "salt" -> saltPolygon(w,at,r);
            case "tor","chalk","kopje" -> {
                int h=switch(motif) {
                    case "tor" -> 3+r.nextInt(5);
                    case "chalk" -> 3+r.nextInt(5);
                    default -> 2+r.nextInt(4);
                };
                int rad=motif.equals("chalk")?3+r.nextInt(2):2+r.nextInt(2);
                yield outcrop(w,at,r,p.rock(),h,rad,false);
            }
            case "driftwood" -> {
                Direction d=Direction.Type.HORIZONTAL.random(r);
                BlockState wood=(r.nextBoolean()?Blocks.STRIPPED_OAK_WOOD:Blocks.SPRUCE_WOOD).getDefaultState();
                int length=2+r.nextInt(4);
                boolean placed=false;
                for(int n=0;n<length;n++) {
                    BlockPos next=w.getTopPosition(Heightmap.Type.OCEAN_FLOOR_WG,at.offset(d,n));
                    if(Math.abs(next.getY()-at.getY())>1 || !w.isAir(next))break;
                    placed|=place(w,next,wood.with(PillarBlock.AXIS,d.getAxis()),false);
                    if(n==1 && length>3) {
                        Direction fork=r.nextBoolean()?d.rotateYClockwise():d.rotateYCounterclockwise();
                        BlockPos arm=next.offset(fork);
                        if(w.getBlockState(arm.down()).isSolidBlock(w,arm.down()))
                            place(w,arm,wood.with(PillarBlock.AXIS,fork.getAxis()),false);
                    }
                }
                yield placed;
            }
            case "reeds" -> reedbed(w,at,r);
            case "caldera","volcano","ash_slope" -> volcanicDetail(w,at,r,motif,patch);
            default -> meadow(w,at,r,motif);
        };
    }
    private static boolean freshwaterHabitat(StructureWorldAccess world,BlockPos surface,Random random,BiomeAtlas.Palette p,double patch) {
        boolean placed=false;
        boolean cold = p.id().equals("glacial_tarn") || p.id().equals("meltwater_brook");
        // 1. Lush submerged freshwater river pondweed & floating lotus/duckweed coves
        for(int i=0;i<11;i++) {
            BlockPos q=surface.add(random.nextInt(11)-5,0,random.nextInt(11)-5);
            if(!world.isValidForSetBlock(q)) continue;
            BlockPos bed=world.getTopPosition(Heightmap.Type.OCEAN_FLOOR_WG,q);
            int depth=surface.getY()-bed.getY();
            if(depth<1 || depth>6 || !world.getBlockState(bed).isOf(Blocks.WATER)) continue;
            if(!cold && depth<=2 && random.nextInt(4)==0 && world.isAir(surface.withY(bed.getY()+depth))) {
                BlockPos top=new BlockPos(q.getX(),surface.getY(),q.getZ());
                if(world.isAir(top) && world.getBlockState(top.down()).isOf(Blocks.WATER)) {
                    int pick=random.nextInt(6);
                    BlockState pad = pick==0 ? WildPlant.WATER_LOTUS.getDefaultState()
                        : pick==1 ? MarineBlocks.WATER_HYACINTH.getDefaultState()
                        : pick<=3 ? MarineBlocks.DUCKWEED.getDefaultState() : Blocks.LILY_PAD.getDefaultState();
                    if(pad.canPlaceAt(world,top)) placed|=place(world,top,pad,false);
                }
            } else if(random.nextInt(4)==0 && MarineBlocks.RIVER_MOSS_MAT.getDefaultState().canPlaceAt(world,bed)) {
                placed|=place(world,bed,MarineBlocks.RIVER_MOSS_MAT.getDefaultState(),true);
            } else if(random.nextInt(3)!=0 && MarineBlocks.RIVER_PONDWEED.getDefaultState().canPlaceAt(world,bed)) {
                placed|=place(world,bed,MarineBlocks.RIVER_PONDWEED.getDefaultState(),true);
            } else if(Blocks.SEAGRASS.getDefaultState().canPlaceAt(world,bed)) {
                placed|=place(world,bed,Blocks.SEAGRASS.getDefaultState(),true);
            }
        }
        // 2. Emergent moss-capped river/lake boulders in shallow riffles
        if(patch>.58 && random.nextInt(3)==0) {
            BlockPos bed=world.getTopPosition(Heightmap.Type.OCEAN_FLOOR_WG,surface);
            int depth=surface.getY()-bed.getY();
            if(depth>=1 && depth<=3) {
                BlockState stone = (cold ? Blocks.ANDESITE : Wilderness.FIELDSTONE).getDefaultState();
                for(int y=0;y<=depth;y++) placed|=place(world,bed.up(y),stone,true);
                if(random.nextBoolean()) place(world,bed.up(depth+1),Blocks.MOSS_CARPET.getDefaultState(),false);
                for(Direction d:Direction.Type.HORIZONTAL) {
                    if(random.nextInt(3)==0) place(world,bed.offset(d),stone,true);
                }
            }
        }
        // 3. Half-submerged mossy driftwood snag along calm river & lake edges
        if(!cold && patch<.36 && random.nextInt(4)==0) {
            BlockPos bed=world.getTopPosition(Heightmap.Type.OCEAN_FLOOR_WG,surface);
            int depth=surface.getY()-bed.getY();
            if(depth==1 || depth==2) {
                Direction along=Direction.Type.HORIZONTAL.random(random);
                BlockState log=Blocks.OAK_LOG.getDefaultState().with(PillarBlock.AXIS,along.getAxis());
                for(int step=0;step<3+random.nextInt(2);step++) {
                    BlockPos pos=bed.offset(along,step).up(depth-1);
                    if(!world.getBlockState(pos).isOf(Blocks.WATER) && !world.isAir(pos)) break;
                    placed|=place(world,pos,log,true);
                    if(world.isAir(pos.up()) && random.nextBoolean()) place(world,pos.up(),Blocks.MOSS_CARPET.getDefaultState(),false);
                }
            }
        }
        return placed;
    }

    private static boolean deepPelagic(StructureWorldAccess w,BlockPos surface,Random r,double patch) {
        BlockPos bed=w.getTopPosition(Heightmap.Type.OCEAN_FLOOR_WG,surface);
        int depth=surface.getY()-bed.getY();
        if(depth<8 || !w.getBlockState(bed).isOf(Blocks.WATER)) return false;
        boolean placed=false;
        // Giant twilight kelp towers & sunken basalt outcrops with luminous sea fans
        for(int i=0;i<7;i++) {
            BlockPos q=w.getTopPosition(Heightmap.Type.OCEAN_FLOOR_WG,bed.add(r.nextInt(9)-4,0,r.nextInt(9)-4));
            if(!w.getBlockState(q).isOf(Blocks.WATER)) continue;
            if(patch>.38 && r.nextInt(3)==0 && Blocks.KELP.getDefaultState().canPlaceAt(w,q)) {
                int h=Math.min(surface.getY()-q.getY()-4, 6+r.nextInt(12));
                for(int y=0;y<h && w.getBlockState(q.up(y)).isOf(Blocks.WATER);y++) {
                    placed|=place(w,q.up(y),(y==h-1?Blocks.KELP:Blocks.KELP_PLANT).getDefaultState(),true);
                }
            } else if(r.nextInt(4)==0 && MarineBlocks.RED_KELP.getDefaultState().canPlaceAt(w,q)) {
                placed|=place(w,q,MarineBlocks.RED_KELP.getDefaultState(),true);
            } else if(r.nextInt(4)==0 && MarineBlocks.GLOWING_SEA_PEN.getDefaultState().canPlaceAt(w,q)) {
                placed|=place(w,q,MarineBlocks.GLOWING_SEA_PEN.getDefaultState(),true);
            } else if(r.nextInt(3)==0 && MarineBlocks.LUMINOUS_SEA_FAN.getDefaultState().canPlaceAt(w,q)) {
                placed|=place(w,q,MarineBlocks.LUMINOUS_SEA_FAN.getDefaultState(),true);
            } else if(r.nextInt(3)==0 && MarineBlocks.SEA_ANEMONE.getDefaultState().canPlaceAt(w,q)) {
                placed|=place(w,q,MarineBlocks.SEA_ANEMONE.getDefaultState(),true);
            }
        }
        if(patch>.64 && r.nextInt(3)==0) {
            placed|=outcrop(w,bed,r,Blocks.DEEPSLATE.getDefaultState(),4+r.nextInt(5),2+r.nextInt(2),true);
        }
        return placed;
    }

    private static boolean sunkenSeamount(StructureWorldAccess w,BlockPos surface,Random r,double patch) {
        BlockPos bed=w.getTopPosition(Heightmap.Type.OCEAN_FLOOR_WG,surface);
        int depth=surface.getY()-bed.getY();
        if(depth<6 || !w.getBlockState(bed).isOf(Blocks.WATER)) return false;
        boolean placed=outcrop(w,bed,r,Blocks.BASALT.getDefaultState(),3+r.nextInt(6),2+r.nextInt(2),true);
        if(patch>.60 && r.nextInt(3)==0) {
            BlockPos crown=w.getTopPosition(Heightmap.Type.OCEAN_FLOOR_WG,bed);
            if(w.getBlockState(crown).isOf(Blocks.WATER)) {
                placed|=place(w,crown,MarineBlocks.HYDROTHERMAL_VENT.getDefaultState(),true);
            }
        }
        for(int i=0;i<10;i++) {
            BlockPos q=w.getTopPosition(Heightmap.Type.OCEAN_FLOOR_WG,bed.add(r.nextInt(9)-4,0,r.nextInt(9)-4));
            if(!w.getBlockState(q).isOf(Blocks.WATER)) continue;
            BlockState flora = switch(r.nextInt(4)) {
                case 0 -> MarineBlocks.LUMINOUS_SEA_FAN.getDefaultState();
                case 1 -> MarineBlocks.ABYSSAL_TUBE_WORM.getDefaultState();
                case 2 -> MarineBlocks.SEA_ANEMONE.getDefaultState();
                default -> MarineBlocks.ABYSSAL_KELP.getDefaultState();
            };
            if(flora.canPlaceAt(w,q)) placed|=place(w,q,flora,true);
        }
        return placed;
    }

    private static boolean abyssalTrench(StructureWorldAccess w,BlockPos surface,Random r,double patch) {
        BlockPos bed=w.getTopPosition(Heightmap.Type.OCEAN_FLOOR_WG,surface);
        int depth=surface.getY()-bed.getY();
        if(depth<12 || !w.getBlockState(bed).isOf(Blocks.WATER)) return false;
        boolean placed=false;
        // Jagged obsidian & deepslate abyssal pillars rising from the pitch-dark trench floor
        if(patch>.52 && r.nextInt(2)==0) {
            BlockState rock=(r.nextInt(3)==0?Blocks.OBSIDIAN:Blocks.DEEPSLATE).getDefaultState();
            placed|=outcrop(w,bed,r,rock,5+r.nextInt(8),2+r.nextInt(2),true);
        }
        // Glowing bioluminescent abyssal flora gardens illuminating the deep ocean
        for(int i=0;i<12;i++) {
            BlockPos q=w.getTopPosition(Heightmap.Type.OCEAN_FLOOR_WG,bed.add(r.nextInt(11)-5,0,r.nextInt(11)-5));
            if(!w.getBlockState(q).isOf(Blocks.WATER)) continue;
            BlockState flora = switch(r.nextInt(5)) {
                case 0,1 -> MarineBlocks.ABYSSAL_KELP.getDefaultState();
                case 2,3 -> MarineBlocks.LUMINOUS_SEA_FAN.getDefaultState();
                default -> MarineBlocks.ABYSSAL_TUBE_WORM.getDefaultState();
            };
            if(flora.canPlaceAt(w,q)) placed|=place(w,q,flora,true);
        }
        return placed;
    }

    private static boolean hydrothermalVentField(StructureWorldAccess w,BlockPos surface,Random r,double patch) {
        BlockPos bed=w.getTopPosition(Heightmap.Type.OCEAN_FLOOR_WG,surface);
        int depth=surface.getY()-bed.getY();
        if(depth<10 || !w.getBlockState(bed).isOf(Blocks.WATER)) return false;
        boolean placed=false;
        // Build active basalt/blackstone black-smoker chimneys capped with erupting HydrothermalVentBlocks
        int chimneys = patch>.45 ? 1+r.nextInt(2) : 1;
        for(int c=0;c<chimneys;c++) {
            BlockPos base=w.getTopPosition(Heightmap.Type.OCEAN_FLOOR_WG,bed.add(r.nextInt(7)-3,0,r.nextInt(7)-3));
            if(!w.getBlockState(base).isOf(Blocks.WATER)) continue;
            int h=2+r.nextInt(4);
            place(w,base.down(),Blocks.MAGMA_BLOCK.getDefaultState(),true);
            for(int y=0;y<h;y++) {
                placed|=place(w,base.up(y),(y==0?Blocks.BLACKSTONE:Blocks.BASALT).getDefaultState(),true);
            }
            for(Direction d:Direction.Type.HORIZONTAL) {
                if(r.nextBoolean()) place(w,base.offset(d),Blocks.BLACKSTONE.getDefaultState(),true);
            }
            if(w.getBlockState(base.up(h)).isOf(Blocks.WATER)) {
                placed|=place(w,base.up(h),MarineBlocks.HYDROTHERMAL_VENT.getDefaultState(),true);
            }
        }
        // Dense colonies of crimson hydrothermal tube worms and glowing fans around the warm vents
        for(int i=0;i<14;i++) {
            BlockPos q=w.getTopPosition(Heightmap.Type.OCEAN_FLOOR_WG,bed.add(r.nextInt(11)-5,0,r.nextInt(11)-5));
            if(!w.getBlockState(q).isOf(Blocks.WATER)) continue;
            BlockState flora = r.nextInt(3)!=0
                ? MarineBlocks.ABYSSAL_TUBE_WORM.getDefaultState()
                : (r.nextBoolean() ? MarineBlocks.LUMINOUS_SEA_FAN.getDefaultState() : MarineBlocks.ABYSSAL_KELP.getDefaultState());
            if(flora.canPlaceAt(w,q)) placed|=place(w,q,flora,true);
        }
        return placed;
    }

    private static boolean volcanicDetail(StructureWorldAccess w,BlockPos origin,Random r,String motif,double patch) {
        boolean placed=false;
        if(motif.equals("caldera")) {
            if(r.nextInt(2)==0) {
                placed|=outcrop(w,origin,r,(r.nextBoolean()?Blocks.OBSIDIAN:Blocks.BASALT).getDefaultState(),3+r.nextInt(5),2,false);
            }
            if(r.nextInt(2)==0 && w.isAir(origin)) {
                place(w,origin.down(),Blocks.MAGMA_BLOCK.getDefaultState(),false);
                placed|=place(w,origin,MarineBlocks.VOLCANIC_FUMAROLE.getDefaultState(),false);
            }
            return placed;
        }
        if(motif.equals("volcano")) {
            if(patch>.50 && r.nextInt(3)!=0) {
                placed|=outcrop(w,origin,r,(r.nextBoolean()?Blocks.BASALT:Blocks.BLACKSTONE).getDefaultState(),2+r.nextInt(5),2,false);
            }
            if(r.nextInt(3)==0 && w.isAir(origin)) {
                place(w,origin.down(),Blocks.MAGMA_BLOCK.getDefaultState(),false);
                placed|=place(w,origin,MarineBlocks.VOLCANIC_FUMAROLE.getDefaultState(),false);
            }
            return placed;
        }
        // ash_slope: volcanic boulders, steaming geothermal vents, and pioneer fireweed / yucca
        if(patch>.62 && r.nextInt(3)==0) {
            placed|=outcrop(w,origin,r,Blocks.BASALT.getDefaultState(),2+r.nextInt(3),2,false);
        }
        if(patch>.55 && r.nextInt(4)==0 && w.isAir(origin)) {
            placed|=place(w,origin,MarineBlocks.VOLCANIC_FUMAROLE.getDefaultState(),false);
        }
        for(int i=0;i<6;i++) {
            BlockPos q=w.getTopPosition(Heightmap.Type.OCEAN_FLOOR_WG,origin.add(r.nextInt(9)-4,0,r.nextInt(9)-4));
            if(!w.isAir(q)) continue;
            BlockState plant = r.nextInt(3)==0 ? WildPlant.FIREWEED.getDefaultState() : WildPlant.ROCK_LICHEN.getDefaultState();
            if(plant.canPlaceAt(w,q)) placed|=place(w,q,plant,false);
        }
        return placed;
    }
    private static boolean jointedTor(StructureWorldAccess world,BlockPos origin,Random random) {
        Direction along=Direction.Type.HORIZONTAL.random(random);
        boolean placed=false;
        for(int stack=0;stack<2;stack++) {
            BlockPos base=world.getTopPosition(Heightmap.Type.OCEAN_FLOOR_WG,origin.offset(along,stack*6));
            if(!world.isAir(base) || Math.abs(base.getY()-origin.getY())>3)continue;
            int layers=stack==0?3+random.nextInt(2):2;
            for(int y=0;y<layers;y++) {
                int halfWidth=y==layers-1?1:2;
                int shift=y/2;
                for(int u=-3;u<=3;u++)for(int v=-halfWidth;v<=halfWidth;v++){
                    if(u*u+2*v*v>12)continue;
                    BlockPos face=base.offset(along,u+shift).offset(along.rotateYClockwise(),v).up(y);
                    if(y==0 && !world.getBlockState(face.down()).isSolidBlock(world,face.down()))continue;
                    if(y>0 && !world.getBlockState(face.down()).isOf(Blocks.GRANITE))continue;
                    placed|=place(world,face,Blocks.GRANITE.getDefaultState(),false);
                }
            }
        }
        return placed;
    }
    private static boolean fallenTree(StructureWorldAccess world,BlockPos origin,Random random,boolean spruce) {
        Direction along=Direction.Type.HORIZONTAL.random(random);
        BlockState trunk=(spruce?Blocks.SPRUCE_LOG:Blocks.OAK_LOG).getDefaultState();
        int length=4+random.nextInt(4);
        boolean placed=false;
        for(int step=0;step<length;step++) {
            BlockPos foot=world.getTopPosition(Heightmap.Type.OCEAN_FLOOR_WG,origin.offset(along,step));
            if(Math.abs(foot.getY()-origin.getY())>1 || !world.isAir(foot))break;
            placed|=place(world,foot,trunk.with(PillarBlock.AXIS,along.getAxis()),false);
            if(step==0){
                place(world,foot.up(),Blocks.ROOTED_DIRT.getDefaultState(),false);
                place(world,foot.offset(along.rotateYClockwise()),Blocks.ROOTED_DIRT.getDefaultState(),false);
            } else if(step==length/2) {
                place(world,foot.offset(along.rotateYCounterclockwise()),trunk.with(PillarBlock.AXIS,along.rotateYClockwise().getAxis()),false);
            } else if(random.nextInt(3)==0) {
                BlockState garnish = random.nextInt(3)==0
                    ? (spruce ? WildPlant.GOLDEN_CHANTERELLE : WildPlant.MOREL_MUSHROOM).getDefaultState()
                    : Blocks.MOSS_CARPET.getDefaultState();
                if(garnish.canPlaceAt(world,foot.up())) place(world,foot.up(),garnish,false);
            }
        }
        return placed;
    }

    private static boolean boulderFan(StructureWorldAccess world,BlockPos crest,Random random,BlockState rock){
        Direction downhill=Direction.NORTH;
        int lowest=crest.getY();
        for(Direction d:Direction.Type.HORIZONTAL){
            int y=world.getTopPosition(Heightmap.Type.OCEAN_FLOOR_WG,crest.offset(d,4)).getY();
            if(y<lowest){lowest=y;downhill=d;}
        }
        boolean placed=false;
        for(int i=0;i<5;i++){
            BlockPos foot=crest.offset(downhill,i*2).offset(downhill.rotateYClockwise(),random.nextInt(5)-2);
            foot=world.getTopPosition(Heightmap.Type.OCEAN_FLOOR_WG,foot);
            if(!world.isAir(foot) || Math.abs(foot.getY()-crest.getY())>10)continue;
            placed|=outcrop(world,foot,random,rock,i<2?2:1,i<2?2:1,false);
        }
        return placed;
    }
    private static BlockPos bank(StructureWorldAccess w,BlockPos water,Random r) {
        int start=r.nextInt(4);
        // An alder crown can extend seven more blocks. Keep every write within the feature's neighboring chunks.
        for(int distance=1;distance<=8;distance++) for(int i=0;i<4;i++) {
            BlockPos p=water.offset(Direction.fromHorizontal((start+i)&3),distance);
            if(!w.isValidForSetBlock(p))continue;
            p=w.getTopPosition(Heightmap.Type.WORLD_SURFACE_WG,p);
            if(Math.abs(p.getY()-water.getY())>3 || !w.isAir(p))continue;
            var below=w.getBlockState(p.down());
            if(below.isSolidBlock(w,p.down()) && !(below.getBlock() instanceof LeavesBlock))return p;
        }
        return null;
    }
    private static boolean reedbed(StructureWorldAccess w,BlockPos bank,Random r) {
        boolean any=false;
        for(int i=0;i<18;i++) {
            BlockPos p=bank.add(r.nextInt(7)-3,0,r.nextInt(7)-3);
            if(!w.isValidForSetBlock(p))continue;
            p=w.getTopPosition(Heightmap.Type.WORLD_SURFACE_WG,p);
            var cane=Blocks.SUGAR_CANE.getDefaultState();
            if(w.isAir(p) && cane.canPlaceAt(w,p)) {
                int height=1+r.nextInt(3);
                for(int y=0;y<height && w.isAir(p.up(y));y++)any|=place(w,p.up(y),cane,false);
            } else {
                BlockState sedge=r.nextInt(3)==0?WildPlant.CATTAIL.getDefaultState()
                    :r.nextBoolean()?Blocks.SHORT_GRASS.getDefaultState():Blocks.FERN.getDefaultState();
                if(w.isAir(p) && sedge.canPlaceAt(w,p))any|=place(w,p,sedge,false);
            }
        }
        return any;
    }
    private static boolean grassland(StructureWorldAccess w,BlockPos origin,Random r,String motif,double patch) {
        // The same swaths extend across chunk boundaries. Walkable short turf separates the taller stands.
        boolean flowers=switch(motif) {
            case "poppies" -> patch>.46;
            case "oxbow" -> patch>.60;
            case "downland" -> patch>.67;
            default -> patch>.77;
        };
        if(motif.equals("downland") && patch<.19 && r.nextInt(6)==0)
            return outcrop(w,origin,r,Blocks.CALCITE.getDefaultState(),1,1,false);
        if(flowers) return meadow(w,origin,r,motif);
        boolean any=false;
        Direction along=Direction.fromHorizontal((int)(dev.mcmax.water.Field.unit(w.getSeed()+51,0,0)*4));
        for(int i=0;i<12;i++) {
            BlockPos p=origin.offset(along,r.nextInt(15)-7).offset(along.rotateYClockwise(),r.nextInt(7)-3);
            p=w.getTopPosition(Heightmap.Type.OCEAN_FLOOR_WG,p);
            if(!w.isAir(p) || !Blocks.SHORT_GRASS.getDefaultState().canPlaceAt(w,p)) continue;
            if(patch>.36 && r.nextInt(motif.equals("oatgrass")?2:4)==0 && w.isAir(p.up()) && !w.isOutOfHeightLimit(p.up())) {
                TallPlantBlock.placeAt(w,Blocks.TALL_GRASS.getDefaultState(),p,Block.NOTIFY_LISTENERS);
                any=true;
            } else {
                Block grass=Blocks.SHORT_GRASS;
                if(patch>.32 && r.nextInt(3)==0) grass=switch(motif) {
                    case "bluestem" -> WildPlant.BLUESTEM;
                    case "oatgrass" -> WildPlant.OATS;
                    default -> Blocks.SHORT_GRASS;
                };
                any|=place(w,p,grass.getDefaultState(),false);
            }
        }
        return any;
    }
    private static boolean meadow(StructureWorldAccess w,BlockPos origin,Random r,String motif) {
        Block[] plants=switch(motif) {
            case "bluebells" -> new Block[]{WildPlant.BLUEBELL,WildPlant.FOXGLOVE,WildPlant.SWORD_FERN,WildPlant.WILD_GARLIC,WildPlant.MOREL_MUSHROOM,WildBerryBush.WILD_BLACKBERRY_BUSH,WildBerryBush.ELDERBERRY_BUSH};
            case "marigold" -> new Block[]{WildPlant.MARIGOLD,WildPlant.MEADOWSWEET,WildPlant.BOG_MYRTLE,WildPlant.WILD_MINT,WildPlant.CATTAIL,WildBerryBush.CLOUDBERRY_BUSH,WildBerryBush.CRANBERRY_BUSH};
            case "fireweed" -> new Block[]{WildPlant.FIREWEED,WildPlant.SILVER_LUPINE,WildPlant.FOXGLOVE,WildBerryBush.BILBERRY_BUSH,WildBerryBush.WILD_BLACKBERRY_BUSH,WildBerryBush.ELDERBERRY_BUSH,WildPlant.MOREL_MUSHROOM};
            case "flowers" -> new Block[]{WildPlant.SILVER_LUPINE,WildPlant.MEADOWSWEET,WildPlant.FOXGLOVE,WildPlant.WILD_LAVENDER,WildPlant.GOLDEN_GOLDENROD,Blocks.CORNFLOWER,WildPlant.WILD_LEEK};
            case "heath" -> new Block[]{WildPlant.HEATHER,WildPlant.WILD_LAVENDER,WildPlant.BOG_MYRTLE,WildBerryBush.BILBERRY_BUSH,WildPlant.ROCK_LICHEN};
            case "ferns" -> new Block[]{WildPlant.SWORD_FERN,WildPlant.FIDDLEHEAD_FERN,Blocks.FERN,WildPlant.GOLDEN_CHANTERELLE,WildPlant.PORCINI_MUSHROOM,WildPlant.MOREL_MUSHROOM,WildPlant.LADY_SLIPPER_ORCHID,WildPlant.WILD_GARLIC,WildPlant.BLUEBELL};
            case "cloud_ferns" -> new Block[]{WildPlant.SWORD_FERN,WildPlant.FIDDLEHEAD_FERN,WildPlant.WILD_TARO,WildPlant.CLOUD_ORCHID,WildPlant.RED_HELICONIA,WildPlant.WILD_GINGER,WildBerryBush.WILD_FIG_BUSH};
            case "estuary" -> new Block[]{WildPlant.SEA_OATS,WildPlant.SEA_THRIFT,WildPlant.CATTAIL,WildPlant.MARIGOLD,WildPlant.WILD_MINT};
            case "downland" -> new Block[]{WildPlant.SILVER_LUPINE,WildPlant.WILD_LAVENDER,Blocks.AZURE_BLUET,WildPlant.MEADOWSWEET,WildPlant.PRAIRIE_SAGE};
            case "bluestem" -> new Block[]{WildPlant.SILVER_LUPINE,WildPlant.GOLDEN_GOLDENROD,WildPlant.WILD_ONION,WildPlant.PRAIRIE_SAGE,WildPlant.BLUESTEM,Blocks.CORNFLOWER};
            case "poppies" -> new Block[]{Blocks.POPPY,Blocks.POPPY,WildPlant.GOLDEN_GOLDENROD,WildPlant.MEADOWSWEET,WildPlant.WILD_LEEK};
            case "oxbow" -> new Block[]{WildPlant.MEADOWSWEET,WildPlant.WILD_MINT,WildPlant.WILD_ONION,WildPlant.BOG_MYRTLE,WildPlant.WILD_LEEK,WildPlant.MARIGOLD};
            case "oatgrass" -> new Block[]{WildPlant.OATS,WildPlant.GOLDEN_GOLDENROD,WildPlant.SILVER_LUPINE,WildPlant.PRAIRIE_SAGE,Blocks.OXEYE_DAISY};
            case "cotton" -> new Block[]{WildPlant.COTTONGRASS,WildPlant.ARCTIC_WILLOW,WildBerryBush.CROWBERRY_BUSH,WildBerryBush.CLOUDBERRY_BUSH,WildBerryBush.CRANBERRY_BUSH};
            case "lichen" -> new Block[]{WildPlant.ROCK_LICHEN,WildPlant.ARCTIC_WILLOW,WildPlant.GLACIER_LILY,WildBerryBush.CROWBERRY_BUSH,WildPlant.ARCTIC_POPPY};
            case "alpine" -> new Block[]{WildPlant.ALPINE_EDELWEISS,WildPlant.ALPINE_GENTIAN,WildPlant.GLACIER_LILY,WildPlant.SILVER_LUPINE,WildPlant.SAXIFRAGE,WildPlant.ROCK_LICHEN};
            case "saxifrage" -> new Block[]{WildPlant.SAXIFRAGE,WildPlant.ALPINE_EDELWEISS,WildPlant.ALPINE_GENTIAN,WildPlant.ROCK_LICHEN,WildPlant.HEATHER};
            case "steppe" -> new Block[]{WildPlant.PRAIRIE_SAGE,WildPlant.BLOOMING_YUCCA,WildPlant.DESERT_OCOTILLO,WildPlant.DESERT_AGAVE,WildPlant.DESERT_MARIGOLD,WildBerryBush.PRICKLY_PEAR};
            default -> new Block[]{Blocks.SHORT_GRASS,WildPlant.PRAIRIE_SAGE,WildPlant.MEADOWSWEET};
        };
        boolean any=false;
        double drift=dev.mcmax.water.Field.noise(w.getSeed()+437,origin.getX(),origin.getZ(),26);
        Block primary=plants[Math.min(plants.length-1,(int)(drift*plants.length))];
        for(int i=0;i<15;i++) {
            BlockPos p=origin.add(r.nextInt(11)-5,2,r.nextInt(11)-5);
            Block chosen=r.nextInt(4)==0?plants[r.nextInt(plants.length)]:primary;
            BlockState accent=chosen instanceof WildBerryBush bush?bush.ripeState(r):chosen.getDefaultState();
            for(int y=0;y<6;y++,p=p.down()) {
                if(w.isAir(p) && accent.canPlaceAt(w,p)) {
                    any|=place(w,p,accent,false);
                    break;
                }
            }
        }
        return any;
    }
    private static boolean tree(StructureWorldAccess w,BlockPos p,Random r,String type) {
        boolean conifer=switch(type) {case "spirepine","pine","larch","krummholz" -> true; default -> false;};
        Block wood=conifer ? Blocks.SPRUCE_LOG : switch(type) {
            case "aspen" -> Blocks.BIRCH_LOG; case "canopy","buttress" -> Blocks.JUNGLE_LOG;
            case "acacia" -> Blocks.ACACIA_LOG; case "cypress" -> Blocks.MANGROVE_LOG;
            case "beech" -> Blocks.DARK_OAK_LOG; default -> Blocks.OAK_LOG;
        };
        Block leaf=conifer ? (type.equals("larch")?Blocks.OAK_LEAVES:Blocks.SPRUCE_LEAVES) : switch(type) {
            case "aspen" -> Blocks.BIRCH_LEAVES; case "canopy","buttress" -> Blocks.JUNGLE_LEAVES;
            case "acacia" -> Blocks.ACACIA_LEAVES; case "cypress" -> Blocks.MANGROVE_LEAVES;
            case "beech" -> Blocks.OAK_LEAVES; default -> Blocks.OAK_LEAVES;
        };
        int h=switch(type) {
            case "spirepine" -> 16+r.nextInt(11);
            case "canopy","buttress" -> 15+r.nextInt(11);
            case "beech" -> 11+r.nextInt(6);
            case "aspen" -> 10+r.nextInt(8);
            case "pine","larch" -> 10+r.nextInt(7);
            case "cypress" -> 8+r.nextInt(6);
            case "alder" -> 6+r.nextInt(4);
            case "krummholz" -> 3+r.nextInt(3);
            default -> 7+r.nextInt(5);
        };
        if(w.isOutOfHeightLimit(p.up(h+4))) return false;
        for(int y=0;y<=h;y++) if(!replaceable(w,p.up(y),false)) return false;
        Block barkBlock=conifer ? Blocks.SPRUCE_WOOD : switch(type) {
            case "aspen" -> Blocks.BIRCH_WOOD; case "canopy","buttress" -> Blocks.JUNGLE_WOOD;
            case "acacia" -> Blocks.ACACIA_WOOD; case "cypress" -> Blocks.MANGROVE_WOOD;
            case "beech" -> Blocks.DARK_OAK_WOOD; default -> Blocks.OAK_WOOD;
        };
        BlockState bark=barkBlock.getDefaultState();
        BlockState log=wood.getDefaultState(), leaves=leaf.getDefaultState().with(LeavesBlock.DISTANCE,1);
        for(int y=0;y<h;y++) place(w,p.up(y),log,false);

        // Flared buttress roots grounded cleanly into hillsides (never floating over slopes!).
        if(type.equals("buttress") || type.equals("spirepine") || type.equals("cypress") || type.equals("beech")) {
            int reach=type.equals("buttress")?3:2;
            for(Direction d:Direction.Type.HORIZONTAL) {
                for(int n=1;n<=reach;n++) {
                    int rootH=Math.max(0,reach-n+(type.equals("buttress")?1:0));
                    BlockPos baseRoot=p.offset(d,n);
                    groundColumn(w,baseRoot.down(),bark,4);
                    for(int y=0;y<=rootH;y++) {
                        place(w,baseRoot.up(y),bark.with(PillarBlock.AXIS,d.getAxis()),false);
                    }
                }
            }
        }
        // Ancient 2x2 fluted trunks on the grandest cathedral spruces and rainforest buttress giants (slope-grounded!).
        if((type.equals("spirepine") && h>=21) || (type.equals("buttress") && h>=20)) {
            groundColumn(w,p.add(1,-1,0),log,4);
            groundColumn(w,p.add(0,-1,1),log,4);
            groundColumn(w,p.add(1,-1,1),log,4);
            for(int y=0;y<h-4;y++) {
                place(w,p.add(1,y,0),log,false);
                place(w,p.add(0,y,1),log,false);
                place(w,p.add(1,y,1),log,false);
            }
        }
        if(type.equals("cypress")){
            for(int i=0;i<6;i++){
                BlockPos knee=p.add(r.nextInt(9)-4,0,r.nextInt(9)-4);
                knee=w.getTopPosition(Heightmap.Type.OCEAN_FLOOR_WG,knee);
                if(Math.abs(knee.getY()-p.getY())<=2 && !knee.equals(p)) {
                    var fluid=w.getFluidState(knee);
                    if(fluid.isEmpty() || (fluid.isIn(FluidTags.WATER) && fluid.isStill())) {
                        place(w,knee,Blocks.MANGROVE_ROOTS.getDefaultState().with(
                            net.minecraft.state.property.Properties.WATERLOGGED,!fluid.isEmpty()),true);
                        if(r.nextInt(3)==0 && w.isAir(knee.up())) place(w,knee.up(),bark,false);
                    }
                }
            }
        }

        if(type.equals("aspen")) {
            // Tall slender swaying trunks with airy tiered diamond/oval golden crowns (never blocky cubes).
            Direction lean=Direction.Type.HORIZONTAL.random(r);
            int shiftY=h/2;
            BlockPos topBase=p.offset(lean);
            for(int y=shiftY;y<h;y++) place(w,p.up(y).offset(lean),log,false);
            int depth=Math.max(6,(int)(h*0.60));
            for(int n=0;n<=depth;n++) {
                double frac=(double)n/depth;
                double profile=Math.sin(Math.PI*Math.pow(frac,0.82));
                int radius=n==depth?1:Math.max(1,(int)Math.round(0.9+2.3*profile));
                BlockPos layer=topBase.up(h-depth+n);
                organicCrown(w,layer,leaves,radius,0.22f,r);
            }
            place(w,topBase.up(h+1),leaves,false);
            // Delicate upper side sprig for natural asymmetric birch/aspen silhouette.
            Direction side=lean.rotateYClockwise();
            BlockPos twig=p.up(h-depth/2).offset(side);
            place(w,twig,bark.with(PillarBlock.AXIS,side.getAxis()),false);
            organicCrown(w,twig.offset(side).up(),leaves,2,0.32f,r);
        } else if(type.equals("alder")) {
            // Graceful multi-stemmed riverside alder arching gently out over streams and lakes.
            Direction arch=Direction.Type.HORIZONTAL.random(r);
            for(int stem=0;stem<2;stem++) {
                Direction dir=stem==0?arch:arch.rotateYClockwise();
                BlockPos cur=p.up(1+stem);
                int len=3+r.nextInt(3);
                for(int s=0;s<len;s++) {
                    cur=cur.offset(dir,s%2==0?1:0).up();
                    place(w,cur,bark.with(PillarBlock.AXIS,s%2==0?dir.getAxis():Direction.Axis.Y),false);
                }
                organicCrown(w,cur,leaves,2,0.28f,r);
                organicCrown(w,cur.up(),leaves,2,0.38f,r);
                organicCrown(w,cur.up(2),leaves,1,0.20f,r);
            }
            organicCrown(w,p.up(h-1),leaves,2,0.25f,r);
            organicCrown(w,p.up(h),leaves,3,0.30f,r);
            organicCrown(w,p.up(h+1),leaves,2,0.35f,r);
        } else if(type.equals("acacia") || type.equals("krummholz")) {
            Direction wind=Direction.Type.HORIZONTAL.random(r);
            if(type.equals("krummholz")) {
                // Wind-sculpted gnarled alpine flag-tree hugging the ridge downwind.
                BlockPos tip=p.up(Math.max(1,h-2));
                for(int step=0;step<4;step++) {
                    tip=tip.offset(wind).up(step==1?1:0);
                    place(w,tip,bark.with(PillarBlock.AXIS,wind.getAxis()),false);
                    organicCrown(w,tip.up(),leaves,step==2?2:1,0.30f,r);
                    if(step>=1) place(w,tip.offset(wind.rotateYClockwise()),leaves,false);
                }
                organicCrown(w,tip.offset(wind),leaves,1,0.25f,r);
            } else {
                // Leaning African savanna acacia with forked ascending limbs and layered umbrella canopies.
                BlockPos fork=p.up(h-3);
                for(int branch=0;branch<2;branch++) {
                    Direction d=branch==0?wind:wind.getOpposite().rotateYClockwise();
                    BlockPos tip=fork;
                    int steps=2+r.nextInt(2);
                    for(int s=0;s<steps;s++) {
                        tip=tip.offset(d).up();
                        place(w,tip,bark.with(PillarBlock.AXIS,d.getAxis()),false);
                    }
                    int rad=branch==0?4:3;
                    organicCrown(w,tip,leaves,rad,0.22f,r);
                    organicCrown(w,tip.up(),leaves,Math.max(2,rad-1),0.32f,r);
                }
                organicCrown(w,p.up(h),leaves,3,0.25f,r);
                organicCrown(w,p.up(h+1),leaves,2,0.35f,r);
            }
        } else if(type.equals("larch")) {
            // Feathery golden tamarack / alpine larch with open horizontal whorls for sunlit fen floors.
            for(int y=h/3;y<=h;y++) {
                double taper=(double)(h-y)/(h-h/3+1);
                int tier=(y-h/3)%2;
                int rad=(int)Math.ceil(3.1*taper);
                if(tier==0) organicCrown(w,p.up(y),leaves,Math.min(4,Math.max(1,rad)),0.34f,r);
                else if(rad>=2) organicCrown(w,p.up(y),leaves,Math.max(1,rad-1),0.45f,r);
            }
            place(w,p.up(h+1),leaves,false);
            place(w,p.up(h+2),leaves,false);
        } else if(conifer) {
            // Towering Pacific Northwest cathedral spruces & rugged boreal pines with sunlit whorl gaps.
            int startY=type.equals("spirepine")?Math.max(4,h/4):Math.max(4,h/2-1);
            for(int y=startY;y<=h;y++) {
                double taper=(double)(h-y)/Math.max(1,h-startY);
                int tier=(y-startY)%3;
                double maxRad=type.equals("spirepine")?4.2:3.0;
                int radius=(int)Math.ceil(maxRad*Math.pow(taper,0.85))+(tier==0?1:0);
                if(tier==2 && y<h-2) radius=Math.max(1,radius-1);
                organicCrown(w,p.up(y),leaves,Math.min(5,Math.max(1,radius)),tier==0?0.18f:0.32f,r);
            }
            place(w,p.up(h+1),leaves,false);
            place(w,p.up(h+2),leaves,false);
        } else if(type.equals("beech")) {
            // Grand sweeping cathedral copper beech with staggered ascending limbs & billowing rounded dome.
            for(Direction d:Direction.Type.HORIZONTAL) {
                int startOff=2+r.nextInt(3);
                int len=2+r.nextInt(3);
                BlockPos tip=p.up(h-startOff);
                Direction twist=r.nextBoolean()?d.rotateYClockwise():d.rotateYCounterclockwise();
                for(int n=0;n<len;n++) {
                    tip=tip.offset(d).up(n%2==0?1:0);
                    if(n==len-1 && r.nextBoolean()) tip=tip.offset(twist);
                    place(w,tip,bark.with(PillarBlock.AXIS,d.getAxis()),false);
                }
                organicCrown(w,tip,leaves,3,0.22f,r);
                organicCrown(w,tip.up(),leaves,3,0.28f,r);
                organicCrown(w,tip.up(2),leaves,2,0.32f,r);
            }
            organicCrown(w,p.up(h),leaves,4,0.18f,r);
            organicCrown(w,p.up(h+1),leaves,3,0.25f,r);
            organicCrown(w,p.up(h+2),leaves,2,0.30f,r);
        } else {
            // Monumental kapok / cloud-forest emergents, weeping bayou cypresses, and broad woodland oaks.
            boolean wide=type.equals("buttress") || type.equals("canopy") || type.equals("cypress");
            for(Direction d:Direction.Type.HORIZONTAL) {
                int len=(wide?3:2)+r.nextInt(2);
                BlockPos tip=p.up(h-2-r.nextInt(3));
                for(int n=0;n<len;n++) {
                    tip=tip.offset(d).up(n==len-1?1:n%2);
                    place(w,tip,bark.with(PillarBlock.AXIS,d.getAxis()),false);
                }
                int rBough=wide?3:2;
                organicCrown(w,tip,leaves,rBough,0.22f,r);
                organicCrown(w,tip.up(),leaves,Math.max(2,rBough),0.28f,r);
                organicCrown(w,tip.up(2),leaves,Math.max(1,rBough-1),0.35f,r);
                if(wide) {
                    int drape=type.equals("cypress")?4+r.nextInt(4):2+r.nextInt(3);
                    BlockPos fringe=tip.offset(d,rBough-1);
                    for(int y=0;y<drape;y++) {
                        if(!place(w,fringe.down(y),Blocks.VINE.getDefaultState().with(VineBlock.getFacingProperty(d.getOpposite()),true),false)) break;
                    }
                }
            }
            int dome=wide?4:3;
            organicCrown(w,p.up(h),leaves,dome,0.18f,r);
            organicCrown(w,p.up(h+1),leaves,dome-1,0.24f,r);
            organicCrown(w,p.up(h+2),leaves,Math.max(1,dome-2),0.32f,r);
        }
        // Subtle root-collar ferns, moss, and woodland fungi around mature forest trunks!
        if(type.equals("spirepine") || type.equals("beech") || type.equals("buttress") || type.equals("canopy")) {
            dressTreeBase(w,p,r,type.equals("buttress") || type.equals("canopy"));
        }
        return true;
    }
    private static boolean strandTree(StructureWorldAccess w,BlockPos base,Random random) {
        Direction lean=Direction.Type.HORIZONTAL.random(random);
        int height=4+random.nextInt(3);
        BlockState bark=Blocks.JUNGLE_WOOD.getDefaultState();
        BlockState frond=Blocks.JUNGLE_LEAVES.getDefaultState().with(LeavesBlock.DISTANCE,1);
        if(w.isOutOfHeightLimit(base.up(height+2)))return false;
        BlockPos tip=base;
        for(int y=0;y<height;y++){
            if(!place(w,tip,bark,false))return y>0;
            if(y==height/2) {
                tip=tip.offset(lean);
                if(!place(w,tip,bark.with(PillarBlock.AXIS,lean.getAxis()),false))return true;
            }
            tip=tip.up();
        }
        place(w,tip,frond,false);
        for(Direction arm:Direction.Type.HORIZONTAL) {
            BlockPos leaf=tip.offset(arm);
            place(w,leaf.up(),frond,false);
            place(w,leaf,frond,false);
            place(w,leaf.offset(arm),frond,false);
            place(w,leaf.offset(arm,2).down(),frond,false);
            BlockPos root=base.offset(arm);
            if(w.getBlockState(root.down()).isSolidBlock(w,root.down()))
                place(w,root,Blocks.MANGROVE_ROOTS.getDefaultState(),false);
        }
        return true;
    }
    private static void organicCrown(StructureWorldAccess w,BlockPos center,BlockState leaf,int radius,float edgeTrim,Random r) {
        for(int z=-radius;z<=radius;z++) for(int x=-radius;x<=radius;x++) {
            double distSq=x*x+z*z;
            if(distSq<=radius*radius+.55) {
                boolean rim=distSq>=(radius-0.75)*(radius-0.75);
                if(!rim || r.nextFloat()>edgeTrim) place(w,center.add(x,0,z),leaf,false);
            }
        }
    }

    private static boolean nearWater(StructureWorldAccess w,BlockPos pos,int radius) {
        for(int dx=-radius;dx<=radius;dx+=radius) for(int dz=-radius;dz<=radius;dz+=radius) {
            BlockPos q=pos.add(dx,0,dz);
            if(!w.isValidForSetBlock(q)) continue;
            BlockPos top=w.getTopPosition(Heightmap.Type.WORLD_SURFACE_WG,q).down();
            if(w.getFluidState(top).isIn(FluidTags.WATER)) return true;
        }
        return false;
    }

    /** Mushroom-capped Bryce/Zion stratified sandstone hoodoo (never placed right on wetland margins). */
    private static boolean hoodooSpire(StructureWorldAccess w,BlockPos p,Random r) {
        if(nearWater(w,p,5)) return false;
        int height=6+r.nextInt(8);
        int baseRad=2+r.nextInt(2);
        BlockState[] strata={
            Blocks.RED_TERRACOTTA.getDefaultState(), Blocks.ORANGE_TERRACOTTA.getDefaultState(),
            Blocks.TERRACOTTA.getDefaultState(), Blocks.YELLOW_TERRACOTTA.getDefaultState(),
            Blocks.WHITE_TERRACOTTA.getDefaultState(), Blocks.SMOOTH_RED_SANDSTONE.getDefaultState()
        };
        boolean placed=false;
        for(int y=-1;y<height;y++) {
            double frac=Math.max(0,y)/(double)height;
            // Broad pedestal -> pinched eroded neck -> flared capstone
            double rad=frac<0.28 ? baseRad*(1.0-0.55*frac)
                : frac<0.74 ? Math.max(0.85,baseRad*0.58)
                : frac<0.90 ? baseRad*0.92
                : Math.max(0.75,baseRad*0.62);
            BlockState mat=strata[Math.floorMod((p.getY()+y)/2,strata.length)];
            int lim=(int)Math.ceil(rad);
            for(int x=-lim;x<=lim;x++) for(int z=-lim;z<=lim;z++) {
                if(x*x+z*z<=rad*rad+0.25) placed|=place(w,p.add(x,y,z),mat,false);
            }
        }
        return placed;
    }

    /** Broad flat-topped layered red-sandstone & terracotta mesa butte. */
    private static boolean sandstoneButte(StructureWorldAccess w,BlockPos p,Random r) {
        if(nearWater(w,p,6)) return false;
        int height=5+r.nextInt(6);
        int rad=4+r.nextInt(3);
        boolean placed=false;
        for(int y=-1;y<height;y++) {
            double rLayer=y==height-1 ? rad*0.76 : y==0 || y==-1 ? rad+0.6 : rad*(0.96-0.20*y/height);
            int band=Math.floorMod(p.getY()+y,9);
            BlockState mat=(band<2?Blocks.CUT_RED_SANDSTONE:band<5?Blocks.RED_SANDSTONE
                :band<7?Blocks.ORANGE_TERRACOTTA:Blocks.TERRACOTTA).getDefaultState();
            int lim=(int)Math.ceil(rLayer);
            for(int x=-lim;x<=lim;x++) for(int z=-lim;z<=lim;z++) {
                if(x*x+z*z*0.82<=rLayer*rLayer+0.3) placed|=place(w,p.add(x,y,z),mat,false);
            }
        }
        return placed;
    }

    /** Authentic clustered hexagonal-stepped columnar basalt organs. */
    private static boolean columnarBasalt(StructureWorldAccess w,BlockPos p,Random r) {
        int columns=4+r.nextInt(4);
        boolean placed=false;
        int[][] offsets={{0,0},{1,0},{-1,0},{0,1},{0,-1},{1,1},{-1,1},{1,-1},{-1,-1},{2,0},{0,2}};
        for(int i=0;i<columns && i<offsets.length;i++) {
            int ox=offsets[i][0], oz=offsets[i][1];
            int h=(i==0?4:2)+r.nextInt(i<3?5:4);
            BlockState colMat=(i%3==0?Blocks.SMOOTH_BASALT:i%3==1?Blocks.BASALT:Blocks.BLACKSTONE).getDefaultState();
            for(int y=-1;y<h;y++) {
                placed|=place(w,p.add(ox,y,oz),colMat,false);
            }
        }
        return placed;
    }

    /** Soaring limestone karst tower (vine-draped in jungles) or layered dolomite alpine pinnacle. */
    private static boolean karstPinnacle(StructureWorldAccess w,BlockPos p,Random r,BiomeAtlas.Palette pal) {
        boolean alpine=pal.group().equals("alpine");
        int height=7+r.nextInt(11);
        int rad=2+r.nextInt(2);
        boolean placed=outcrop(w,p,r,pal.rock(),height,rad,false);
        if(!alpine) {
            // Drape mossy ledges and hanging vines onto warm tropical karst towers.
            BlockPos crown=w.getTopPosition(Heightmap.Type.OCEAN_FLOOR_WG,p);
            if(w.isAir(crown)) place(w,crown,Blocks.MOSS_CARPET.getDefaultState(),false);
            for(Direction d:Direction.Type.HORIZONTAL) {
                BlockPos side=p.up(Math.max(2,height-3)).offset(d,rad);
                for(int y=0;y<3+r.nextInt(3);y++) {
                    if(!place(w,side.down(y),Blocks.VINE.getDefaultState().with(VineBlock.getFacingProperty(d.getOpposite()),true),false)) break;
                }
            }
        } else {
            BlockPos crown=w.getTopPosition(Heightmap.Type.OCEAN_FLOOR_WG,p);
            if(w.isAir(crown) && r.nextBoolean()) place(w,crown,Blocks.SNOW.getDefaultState(),false);
        }
        return placed;
    }

    /** Broad sculpted glacial ice serac ridge with snow cap (replaces skinny 1x1 blue-ice poles). */
    private static boolean glacialSerac(StructureWorldAccess w,BlockPos p,Random r,boolean tall) {
        int height=tall?4+r.nextInt(5):2+r.nextInt(3);
        int radX=2+r.nextInt(2);
        int radZ=1+r.nextInt(2);
        boolean placed=false;
        for(int y=-1;y<height;y++) {
            double taper=1.0-0.55*Math.max(0,y)/(double)height;
            double rx=Math.max(1.0,radX*taper), rz=Math.max(0.85,radZ*taper);
            BlockState mat=(y==height-1?Blocks.SNOW_BLOCK:y%2==0?Blocks.PACKED_ICE:Blocks.BLUE_ICE).getDefaultState();
            for(int x=-radX;x<=radX;x++) for(int z=-radZ;z<=radZ;z++) {
                if((x*x)/(rx*rx)+(z*z)/(rz*rz)<=1.15) placed|=place(w,p.add(x,y,z),mat,false);
            }
        }
        return placed;
    }

    /** Low wide rounded glacial erratic boulder nestled into tundra/moraine (never skinny 1x1 poles). */
    private static boolean erraticBoulder(StructureWorldAccess w,BlockPos p,Random r,BlockState rock) {
        int rad=2+r.nextInt(2);
        int height=1+r.nextInt(2);
        boolean placed=false;
        for(int y=-1;y<=height;y++) {
            double rr=y==height?Math.max(1.0,rad-0.85):rad;
            for(int x=-rad;x<=rad;x++) for(int z=-rad;z<=rad;z++) {
                if(x*x+z*z<=rr*rr+0.25) placed|=place(w,p.add(x,y,z),rock,false);
            }
        }
        // Scatter scree chips around the boulder apron.
        for(int i=0;i<4;i++) {
            BlockPos apron=w.getTopPosition(Heightmap.Type.OCEAN_FLOOR_WG,p.add(r.nextInt(7)-3,0,r.nextInt(7)-3));
            if(w.isAir(apron) && w.getBlockState(apron.down()).isSolidBlock(w,apron.down())) {
                place(w,apron,Wilderness.DOLOMITE==null?Blocks.GRAVEL.getDefaultState():net.minecraft.registry.Registries.BLOCK
                    .get(net.minecraft.util.Identifier.of("mcmax2","scree_chips")).getDefaultState(),false);
            }
        }
        return placed;
    }

    /** Flat crystalline salt-flat polygonal pressure rim (never vertical pillars). */
    private static boolean saltPolygon(StructureWorldAccess w,BlockPos p,Random r) {
        int rad=2+r.nextInt(2);
        boolean placed=false;
        for(int x=-rad;x<=rad;x++) for(int z=-rad;z<=rad;z++) {
            int d=Math.max(Math.abs(x),Math.abs(z));
            if(d==rad && (Math.abs(x)+Math.abs(z)<=rad+1)) {
                BlockPos rim=w.getTopPosition(Heightmap.Type.OCEAN_FLOOR_WG,p.add(x,0,z));
                if(Math.abs(rim.getY()-p.getY())<=1 && w.isAir(rim)) {
                    placed|=place(w,rim,(r.nextBoolean()?MarineBlocks.SALT_CRUST:Blocks.CALCITE).getDefaultState(),false);
                }
            }
        }
        return placed;
    }

    /** Colossal 24-38 block Pacific coast redwood with slope-grounded 2x2 cinnamon trunk & branch-supported canopy. */
    private static boolean giantRedwood(StructureWorldAccess w,BlockPos p,Random r) {
        int h=24+r.nextInt(14);
        if(w.isOutOfHeightLimit(p.up(h+4))) return false;
        for(int y=0;y<=h;y++) if(!replaceable(w,p.up(y),false)) return false;
        BlockState log=Blocks.SPRUCE_LOG.getDefaultState();
        BlockState bark=Blocks.STRIPPED_SPRUCE_WOOD.getDefaultState();
        BlockState leaves=Blocks.SPRUCE_LEAVES.getDefaultState().with(LeavesBlock.DISTANCE,1);
        groundColumn(w,p.add(0,-1,0),log,4);
        groundColumn(w,p.add(1,-1,0),log,4);
        groundColumn(w,p.add(0,-1,1),log,4);
        groundColumn(w,p.add(1,-1,1),log,4);
        for(int y=0;y<h;y++) {
            place(w,p.add(0,y,0),log,false);
            place(w,p.add(1,y,0),y<6 && r.nextInt(3)==0?bark:log,false);
            place(w,p.add(0,y,1),y<6 && r.nextInt(3)==0?bark:log,false);
            place(w,p.add(1,y,1),log,false);
        }
        // Broad mossy buttress roots anchoring the giant trunk cleanly into hills & slopes.
        int[][] roots={{-1,0},{-1,1},{2,0},{2,1},{0,-1},{1,-1},{0,2},{1,2}};
        for(int[] rt:roots) {
            groundColumn(w,p.add(rt[0],-1,rt[1]),log,4);
            int rh=2+r.nextInt(4);
            for(int y=0;y<rh;y++) place(w,p.add(rt[0],y,rt[1]),y%2==0?log:bark,false);
            if(r.nextBoolean()) place(w,p.add(rt[0],rh,rt[1]),Blocks.MOSS_CARPET.getDefaultState(),false);
        }
        // High tiered redwood boughs with real structural branches so wide crowns never decay prematurely!
        int startY=(int)(h*0.44);
        for(int y=startY;y<=h;y++) {
            double frac=(double)(y-startY)/Math.max(1,h-startY);
            int tier=(y-startY)%3;
            int rad=(int)Math.ceil(4.6*Math.pow(1.0-frac,0.72))+(tier==0?1:0);
            if(tier==2 && y<h-3) rad=Math.max(2,rad-1);
            if(tier==0 && rad>=3 && y<h-2) {
                for(Direction d:Direction.Type.HORIZONTAL) {
                    int bLen=Math.min(3,rad-1);
                    BlockPos anchor=p.add(d.getOffsetX()>0?1:0,y,d.getOffsetZ()>0?1:0);
                    for(int s=1;s<=bLen;s++) {
                        place(w,anchor.offset(d,s),bark.with(PillarBlock.AXIS,d.getAxis()),false);
                    }
                }
            }
            organicCrown(w,p.add(0,y,0),leaves,Math.min(5,Math.max(1,rad)),0.20f,r);
            organicCrown(w,p.add(1,y,1),leaves,Math.min(4,Math.max(1,rad-1)),0.26f,r);
        }
        place(w,p.add(0,h+1,0),leaves,false);
        place(w,p.add(1,h+1,1),leaves,false);
        place(w,p.add(0,h+2,0),leaves,false);
        dressTreeBase(w,p,r,false);
        return true;
    }

    /** Steaming turquoise mineral hot-spring pools, travertine rims, and erupting geyser vents. */
    private static boolean geyserBasin(StructureWorldAccess w,BlockPos p,Random r,double patch) {
        if(patch>.54 && r.nextInt(2)==0) {
            return hotSpringPool(w,p,r);
        }
        if(patch>.36 && r.nextInt(3)==0) {
            boolean placed=false;
            BlockState sinter=(r.nextBoolean()?Blocks.CALCITE:Blocks.SMOOTH_SANDSTONE).getDefaultState();
            for(Direction d:Direction.Type.HORIZONTAL) place(w,p.offset(d),sinter,false);
            place(w,p.down(),Blocks.MAGMA_BLOCK.getDefaultState(),false);
            placed|=place(w,p,MarineBlocks.VOLCANIC_FUMAROLE.getDefaultState(),false);
            return placed;
        }
        return outcrop(w,p,r,Blocks.CALCITE.getDefaultState(),1+r.nextInt(3),2+r.nextInt(2),false);
    }

    /** Carved steaming mineral hot spring ringed with calcite & yellow/orange thermophilic sinter. */
    private static boolean hotSpringPool(StructureWorldAccess w,BlockPos p,Random r) {
        int rx=2+r.nextInt(3), rz=2+r.nextInt(3);
        boolean placed=false;
        for(int x=-rx-1;x<=rx+1;x++) for(int z=-rz-1;z<=rz+1;z++) {
            double norm=(x*x)/(double)(rx*rx)+(z*z)/(double)(rz*rz);
            if(norm>1.55) continue;
            BlockPos col=p.add(x,0,z);
            if(!w.isValidForSetBlock(col)) continue;
            if(norm<=0.92) {
                int depth=norm<0.40?2:1;
                BlockState bed=(norm<0.25?Blocks.MAGMA_BLOCK:Blocks.CALCITE).getDefaultState();
                w.setBlockState(col.down(depth+1),bed,Block.NOTIFY_LISTENERS);
                for(int d=0;d<depth;d++) {
                    w.setBlockState(col.down(d+1),Blocks.WATER.getDefaultState(),Block.NOTIFY_LISTENERS);
                }
                if(w.isAir(col)) placed=true;
            } else {
                BlockState rim=(norm<1.18?Blocks.ORANGE_TERRACOTTA:norm<1.36?Blocks.YELLOW_TERRACOTTA:Blocks.CALCITE).getDefaultState();
                w.setBlockState(col.down(),rim,Block.NOTIFY_LISTENERS);
                placed=true;
            }
        }
        return placed;
    }

    /** Sun-drenched Mediterranean maquis: umbrella stone pines, slim coastal cypresses & limestone scrub. */
    private static boolean maquisGrove(StructureWorldAccess w,BlockPos p,Random r,double patch) {
        if(patch<.44) return meadow(w,p,r,"heath");
        if(r.nextInt(3)==0) {
            // Iconic slim dark-green Mediterranean coastal cypress spire.
            int h=8+r.nextInt(6);
            if(w.isOutOfHeightLimit(p.up(h+2))) return false;
            for(int y=0;y<=h;y++) if(!replaceable(w,p.up(y),false)) return false;
            BlockState log=Blocks.DARK_OAK_LOG.getDefaultState();
            BlockState leaves=Blocks.SPRUCE_LEAVES.getDefaultState().with(LeavesBlock.DISTANCE,1);
            for(int y=0;y<h-1;y++) place(w,p.up(y),log,false);
            for(int y=2;y<=h;y++) {
                int rad=(y==2 || y>=h-1)?0:1;
                if(rad==0) place(w,p.up(y),leaves,false);
                else {
                    for(Direction d:Direction.Type.HORIZONTAL) place(w,p.up(y).offset(d),leaves,false);
                    if(y>3 && y<h-2 && r.nextBoolean()) place(w,p.up(y).add(1,0,1),leaves,false);
                }
            }
            place(w,p.up(h+1),leaves,false);
            return true;
        }
        // Mediterranean umbrella stone pine with clean curving trunk & wide sunlit parasol crown.
        int h=8+r.nextInt(5);
        if(w.isOutOfHeightLimit(p.up(h+3))) return false;
        for(int y=0;y<=h;y++) if(!replaceable(w,p.up(y),false)) return false;
        Direction lean=Direction.Type.HORIZONTAL.random(r);
        BlockState log=Blocks.ACACIA_LOG.getDefaultState();
        BlockState leaves=Blocks.OAK_LEAVES.getDefaultState().with(LeavesBlock.DISTANCE,1);
        BlockPos top=p;
        for(int y=0;y<h;y++) {
            place(w,top,log,false);
            top=top.up();
            if(y==h/2) top=top.offset(lean);
        }
        // Radial stone-pine umbrella boughs support the broad sunlit parasol crown cleanly.
        BlockState pineBark=Blocks.ACACIA_WOOD.getDefaultState();
        for(Direction d:Direction.Type.HORIZONTAL) {
            place(w,top.down().offset(d),pineBark.with(PillarBlock.AXIS,d.getAxis()),false);
            place(w,top.offset(d,2),pineBark.with(PillarBlock.AXIS,d.getAxis()),false);
        }
        organicCrown(w,top.down(),leaves,3,0.18f,r);
        organicCrown(w,top,leaves,4,0.22f,r);
        organicCrown(w,top.up(),leaves,3,0.28f,r);
        organicCrown(w,top.up(2),leaves,1,0.20f,r);
        return true;
    }

    /** Monumental ancient Baobab with slope-grounded bulbous bottle trunk & upside-down-root crown limbs. */
    private static boolean baobabTree(StructureWorldAccess w,BlockPos p,Random r) {
        int h=9+r.nextInt(6);
        if(w.isOutOfHeightLimit(p.up(h+5))) return false;
        for(int y=0;y<=h;y++) if(!replaceable(w,p.up(y),false)) return false;
        BlockState bark=Blocks.STRIPPED_ACACIA_WOOD.getDefaultState();
        BlockState rough=Blocks.ACACIA_WOOD.getDefaultState();
        BlockState leaves=Blocks.ACACIA_LEAVES.getDefaultState().with(LeavesBlock.DISTANCE,1);
        // Massive swollen bottle trunk (grounded cleanly into slopes, wider at base and mid-belly).
        for(int x=-2;x<=2;x++) for(int z=-2;z<=2;z++) {
            if(x*x+z*z<=4.75) groundColumn(w,p.add(x,-1,z),rough,4);
        }
        for(int y=0;y<h;y++) {
            double rad=(y<=1)?2.15:(y<h-2)?1.75:1.35;
            for(int x=-2;x<=2;x++) for(int z=-2;z<=2;z++) {
                if(x*x+z*z<=rad*rad+0.15) {
                    place(w,p.add(x,y,z),(y<2 || ((x+z+y)&3)==0)?rough:bark,false);
                }
            }
        }
        // Splayed gnarled upward crown limbs (classic "upside-down tree" silhouette).
        for(Direction d:Direction.Type.HORIZONTAL) {
            BlockPos limb=p.up(h-1).offset(d);
            Direction side=r.nextBoolean()?d.rotateYClockwise():d.rotateYCounterclockwise();
            int len=3+r.nextInt(2);
            for(int s=0;s<len;s++) {
                limb=limb.offset(d).up(s>0?1:0);
                if(s==len-1) limb=limb.offset(side);
                place(w,limb,bark,false);
            }
            organicCrown(w,limb.up(),leaves,2,0.30f,r);
            organicCrown(w,limb.up(2),leaves,1,0.25f,r);
        }
        organicCrown(w,p.up(h+1),leaves,3,0.34f,r);
        return true;
    }

    /** Desert canyon palm oasis: leaning date palms framing shaded mossy turquoise spring pools. */
    private static boolean palmOasis(StructureWorldAccess w,BlockPos p,Random r,double patch) {
        if(patch>.62 && r.nextInt(3)==0) {
            // Shaded oasis spring pool ringed by lush moss & sand.
            int rad=2+r.nextInt(2);
            for(int x=-rad-1;x<=rad+1;x++) for(int z=-rad-1;z<=rad+1;z++) {
                double d2=x*x+z*z;
                BlockPos col=p.add(x,0,z);
                if(!w.isValidForSetBlock(col) || d2>(rad+1.2)*(rad+1.2)) continue;
                if(d2<=rad*rad) {
                    w.setBlockState(col.down(2),Blocks.SAND.getDefaultState(),Block.NOTIFY_LISTENERS);
                    w.setBlockState(col.down(),Blocks.WATER.getDefaultState(),Block.NOTIFY_LISTENERS);
                } else {
                    w.setBlockState(col.down(),(r.nextBoolean()?Blocks.MOSS_BLOCK:Blocks.GRASS_BLOCK).getDefaultState(),Block.NOTIFY_LISTENERS);
                }
            }
            return true;
        }
        // Leaning arching date palm with 4-way feathery palm fronds.
        int h=7+r.nextInt(5);
        if(w.isOutOfHeightLimit(p.up(h+3))) return false;
        Direction lean=Direction.Type.HORIZONTAL.random(r);
        BlockState trunk=Blocks.JUNGLE_LOG.getDefaultState();
        BlockState frond=Blocks.JUNGLE_LEAVES.getDefaultState().with(LeavesBlock.DISTANCE,1);
        BlockPos tip=p;
        for(int y=0;y<h;y++) {
            if(!place(w,tip,trunk,false)) return y>2;
            tip=tip.up();
            if(y==h/3 || y==(h*2)/3) tip=tip.offset(lean);
        }
        place(w,tip,frond,false);
        for(Direction d:Direction.Type.HORIZONTAL) {
            BlockPos arm=tip.offset(d);
            place(w,arm.up(),frond,false);
            place(w,arm,frond,false);
            place(w,arm.offset(d),frond,false);
            place(w,arm.offset(d,2).down(),frond,false);
            place(w,arm.offset(d).offset(d.rotateYClockwise()),frond,false);
        }
        return true;
    }

    /** Coastal tidal mudflats: tidal rock/mud pools, salt-marsh reeds, and sea-oat/thrift coastal flora. */
    private static boolean estuaryFlats(StructureWorldAccess w,BlockPos p,Random r,double patch) {
        if(p.getY()<=66 && patch<.45 && r.nextInt(2)==0) return tidalPool(w,p,r);
        if(patch>.68) return reedbed(w,p,r);
        return meadow(w,p,r,"estuary");
    }

    /** Grounds a vertical trunk or root base cleanly down into sloping terrain (max `maxDrop` blocks). */
    private static void groundColumn(StructureWorldAccess w,BlockPos start,BlockState wood,int maxDrop) {
        for(int dy=0;dy<maxDrop;dy++) {
            BlockPos q=start.down(dy);
            if(w.isOutOfHeightLimit(q) || !w.isValidForSetBlock(q)) break;
            BlockState existing=w.getBlockState(q);
            if(existing.isSolidBlock(w,q) && !(existing.getBlock() instanceof LeavesBlock)) break;
            place(w,q,wood,true);
        }
    }

    /** Scatters organic root-collar moss, ferns, and woodland mushrooms around mature forest trunks. */
    private static void dressTreeBase(StructureWorldAccess w,BlockPos trunk,Random r,boolean tropical) {
        for(int i=0;i<5;i++) {
            int dx=r.nextInt(5)-2, dz=r.nextInt(5)-2;
            if(dx==0 && dz==0) continue;
            BlockPos q=w.getTopPosition(Heightmap.Type.OCEAN_FLOOR_WG,trunk.add(dx,0,dz));
            if(Math.abs(q.getY()-trunk.getY())>2 || !w.isAir(q)) continue;
            BlockState accent;
            int roll=r.nextInt(6);
            if(roll==0) accent=(tropical?WildPlant.CLOUD_ORCHID:WildPlant.GOLDEN_CHANTERELLE).getDefaultState();
            else if(roll==1) accent=(tropical?WildPlant.WILD_GINGER:WildPlant.MOREL_MUSHROOM).getDefaultState();
            else if(roll<=3) accent=WildPlant.SWORD_FERN.getDefaultState();
            else accent=Blocks.MOSS_CARPET.getDefaultState();
            if(accent.canPlaceAt(w,q)) place(w,q,accent,false);
        }
    }

    /** Natural mid-story forest/scrub shrub (1-2 blocks tall) providing realistic 3-tier vertical ecology. */
    private static boolean understoryShrub(StructureWorldAccess w,BlockPos p,Random r,BiomeAtlas.Palette pal) {
        if(!w.isAir(p) || !w.isAir(p.up())) return false;
        BlockState stem;
        BlockState leaf;
        BlockState accentLeaf=null;
        if(pal.group().equals("jungle")) {
            stem=Blocks.JUNGLE_LOG.getDefaultState();
            leaf=Blocks.JUNGLE_LEAVES.getDefaultState().with(LeavesBlock.DISTANCE,1);
            accentLeaf=Blocks.FLOWERING_AZALEA_LEAVES.getDefaultState().with(LeavesBlock.DISTANCE,1);
        } else if(pal.group().equals("boreal") || pal.id().equals("giant_redwood_groves") || pal.id().equals("fireweed_glades")) {
            stem=Blocks.SPRUCE_LOG.getDefaultState();
            leaf=Blocks.SPRUCE_LEAVES.getDefaultState().with(LeavesBlock.DISTANCE,1);
        } else if(pal.id().equals("mediterranean_maquis")) {
            stem=Blocks.ACACIA_LOG.getDefaultState();
            leaf=Blocks.AZALEA_LEAVES.getDefaultState().with(LeavesBlock.DISTANCE,1);
            accentLeaf=Blocks.FLOWERING_AZALEA_LEAVES.getDefaultState().with(LeavesBlock.DISTANCE,1);
        } else {
            stem=Blocks.OAK_LOG.getDefaultState();
            leaf=Blocks.OAK_LEAVES.getDefaultState().with(LeavesBlock.DISTANCE,1);
            accentLeaf=Blocks.FLOWERING_AZALEA_LEAVES.getDefaultState().with(LeavesBlock.DISTANCE,1);
        }
        boolean placed=place(w,p,stem,false);
        if(!placed) return false;
        place(w,p.up(),(accentLeaf!=null && r.nextInt(4)==0)?accentLeaf:leaf,false);
        for(Direction d:Direction.Type.HORIZONTAL) {
            BlockPos side=p.offset(d);
            if(r.nextInt(4)!=0) {
                place(w,side,(accentLeaf!=null && r.nextInt(5)==0)?accentLeaf:leaf,false);
            }
            if(r.nextInt(3)==0) {
                place(w,side.up(),leaf,false);
            }
        }
        return true;
    }

    /** Weathered hollow mossy woodland stump with mushrooms tucked in the decayed heartwood. */
    private static boolean hollowStump(StructureWorldAccess w,BlockPos p,Random r,boolean spruce) {
        BlockState wood=(spruce?Blocks.SPRUCE_WOOD:Blocks.OAK_WOOD).getDefaultState();
        int h=2+r.nextInt(2);
        boolean placed=false;
        for(int x=-1;x<=1;x++) for(int z=-1;z<=1;z++) {
            if(x==0 && z==0) continue;
            if(Math.abs(x)+Math.abs(z)==2 && r.nextBoolean()) continue;
            int colH=Math.max(1,h-r.nextInt(2));
            for(int y=0;y<colH;y++) placed|=place(w,p.add(x,y,z),wood,false);
            if(r.nextBoolean()) place(w,p.add(x,colH,z),Blocks.MOSS_CARPET.getDefaultState(),false);
        }
        BlockState inner=(r.nextBoolean()?WildPlant.GOLDEN_CHANTERELLE:WildPlant.MOREL_MUSHROOM).getDefaultState();
        if(inner.canPlaceAt(w,p)) placed|=place(w,p,inner,false);
        return placed;
    }

    /** Shaded mossy woodland groundwater spring pool with ferns & water lilies. */
    private static boolean woodlandSpring(StructureWorldAccess w,BlockPos p,Random r) {
        int rad=2+r.nextInt(2);
        boolean placed=false;
        for(int x=-rad-1;x<=rad+1;x++) for(int z=-rad-1;z<=rad+1;z++) {
            double d2=x*x+z*z;
            BlockPos col=p.add(x,0,z);
            if(!w.isValidForSetBlock(col) || d2>(rad+1.1)*(rad+1.1)) continue;
            if(d2<=rad*rad-0.3) {
                w.setBlockState(col.down(2),(r.nextBoolean()?Blocks.GRAVEL:Blocks.MOSSY_COBBLESTONE).getDefaultState(),Block.NOTIFY_LISTENERS);
                w.setBlockState(col.down(),Blocks.WATER.getDefaultState(),Block.NOTIFY_LISTENERS);
                if(d2<1.2 && r.nextInt(3)==0 && w.isAir(col)) place(w,col,Blocks.LILY_PAD.getDefaultState(),false);
                placed=true;
            } else {
                w.setBlockState(col.down(),(r.nextBoolean()?Blocks.MOSS_BLOCK:Blocks.MOSSY_COBBLESTONE).getDefaultState(),Block.NOTIFY_LISTENERS);
            }
        }
        return placed;
    }

    /** Coastal marine tidal rock pool holding clear saltwater, starfish, and sea anemones. */
    private static boolean tidalPool(StructureWorldAccess w,BlockPos p,Random r) {
        int rad=2;
        boolean placed=false;
        for(int x=-rad;x<=rad;x++) for(int z=-rad;z<=rad;z++) {
            if(x*x+z*z>rad*rad+0.4) continue;
            BlockPos col=p.add(x,0,z);
            if(!w.isValidForSetBlock(col)) continue;
            w.setBlockState(col.down(2),Blocks.GRAVEL.getDefaultState(),Block.NOTIFY_LISTENERS);
            w.setBlockState(col.down(),Blocks.WATER.getDefaultState(),Block.NOTIFY_LISTENERS);
            if(x*x+z*z<=1 && r.nextInt(3)==0) {
                BlockState life=(r.nextBoolean()?MarineBlocks.STARFISH_CLUSTER:MarineBlocks.SEA_ANEMONE).getDefaultState();
                if(life.canPlaceAt(w,col.down())) place(w,col.down(),life,true);
            }
            placed=true;
        }
        return placed;
    }

    /** Sculpted natural stone arch spanning 7-11 blocks across canyons, mesas & rocky headlands. */
    private static boolean stoneArch(StructureWorldAccess w,BlockPos p,Random r,BlockState rock,boolean stratified) {
        Direction dir=Direction.Type.HORIZONTAL.random(r);
        Direction side=dir.rotateYClockwise();
        int halfSpan=4+r.nextInt(2);
        int archH=5+r.nextInt(4);
        boolean placed=false;
        for(int u=-halfSpan;u<=halfSpan;u++) {
            double norm=u/(double)halfSpan;
            int yArch=(int)Math.round(archH*(1.0-norm*norm));
            int thickness=Math.abs(u)>=halfSpan-1?2:1;
            BlockState mat=stratified
                ? (Math.floorMod(p.getY()+yArch,4)==0?Blocks.ORANGE_TERRACOTTA:Math.floorMod(p.getY()+yArch,4)==1?Blocks.RED_TERRACOTTA:Blocks.TERRACOTTA).getDefaultState()
                : rock;
            for(int dy=0;dy<=thickness;dy++) for(int v=-1;v<=1;v++) {
                if(Math.abs(v)==1 && dy==thickness && Math.abs(u)<halfSpan-1) continue;
                BlockPos bp=p.offset(dir,u).offset(side,v).up(yArch+dy);
                placed|=place(w,bp,mat,false);
            }
            // Anchor piers cleanly into the ground on both sides.
            if(Math.abs(u)>=halfSpan-1) {
                for(int y=-2;y<yArch;y++) for(int v=-1;v<=1;v++) {
                    placed|=place(w,p.offset(dir,u).offset(side,v).up(y),mat,false);
                }
            }
        }
        return placed;
    }

    /** Dramatic glacial blue-ice & snow arch spanning high icefields. */
    private static boolean iceArch(StructureWorldAccess w,BlockPos p,Random r) {
        Direction dir=Direction.Type.HORIZONTAL.random(r);
        Direction side=dir.rotateYClockwise();
        int halfSpan=4+r.nextInt(2);
        int archH=4+r.nextInt(4);
        boolean placed=false;
        for(int u=-halfSpan;u<=halfSpan;u++) {
            double norm=u/(double)halfSpan;
            int yArch=(int)Math.round(archH*(1.0-norm*norm));
            for(int v=-1;v<=1;v++) {
                BlockPos bp=p.offset(dir,u).offset(side,v).up(yArch);
                placed|=place(w,bp,(Math.abs(v)==0?Blocks.BLUE_ICE:Blocks.PACKED_ICE).getDefaultState(),false);
                placed|=place(w,bp.up(),Blocks.SNOW_BLOCK.getDefaultState(),false);
            }
            if(Math.abs(u)>=halfSpan-1) {
                for(int y=-2;y<yArch;y++) for(int v=-1;v<=1;v++) {
                    placed|=place(w,p.offset(dir,u).offset(side,v).up(y),Blocks.PACKED_ICE.getDefaultState(),false);
                }
            }
        }
        return placed;
    }

    private static boolean iceberg(StructureWorldAccess w,BlockPos surface,Random random) {
        int height=3+random.nextInt(6);
        int depth=height+2;
        var ice=Blocks.PACKED_ICE.getDefaultState();
        // The keel tapers down from the waterline. Leave the seabed and shore intact.
        for(int down=1;down<=depth;down++) {
            double radius=3.4*Math.sqrt(1-(down-1.0)/depth);
            for(int x=-3;x<=3;x++)for(int z=-3;z<=3;z++) {
                if(x*x+.85*z*z>radius*radius)continue;
                var pos=surface.add(x,-down,z);
                if(w.getBlockState(pos).isOf(Blocks.WATER))place(w,pos,ice,true);
            }
        }
        return outcrop(w,surface,random,ice,height,3,false);
    }
    private static boolean outcrop(StructureWorldAccess w,BlockPos p,Random r,BlockState rock,int height,int radius,boolean submerged) {
        double lean=(r.nextDouble()-.5)*.21;
        for(int y=-1;y<height;y++) {
            double width=Math.max(.65,radius*(1-.68*Math.max(0,y)/height));
            BlockState layer=rock;
            if(rock.isOf(Blocks.CALCITE) && Math.floorMod(p.getY()+y,11)==2) layer=Blocks.DIORITE.getDefaultState();
            if(rock.isOf(Blocks.GRANITE) && Math.floorMod(p.getY()+y,13)==4) layer=Blocks.POLISHED_GRANITE.getDefaultState();
            if(rock.isOf(Blocks.RED_SANDSTONE) && Math.floorMod(p.getY()+y,7)==2) layer=Blocks.CUT_RED_SANDSTONE.getDefaultState();
            if(rock.isOf(Blocks.TERRACOTTA) && Math.floorMod(y,5)==3) width*=.72;
            if(rock.isOf(Blocks.TERRACOTTA)) layer=(Math.floorMod(p.getY()+y,8)<2?Blocks.WHITE_TERRACOTTA:Blocks.ORANGE_TERRACOTTA).getDefaultState();
            for(int x=-radius-2;x<=radius+2;x++) for(int z=-radius;z<=radius;z++)
                if((x-y*lean)*(x-y*lean)+z*z*.85<=width*width+.2) {
                    BlockPos face=p.add(x,y,z);
                    if(!submerged || w.getBlockState(face).isOf(Blocks.WATER) && w.getFluidState(face.up()).isIn(FluidTags.WATER))
                        place(w,face,layer,submerged);
                }
        }
        return true;
    }
    private static boolean replaceable(StructureWorldAccess w,BlockPos p,boolean submerged) {
        var s=w.getBlockState(p);
        return s.isAir() || s.getBlock() instanceof LeavesBlock || (s.isReplaceable() &&
            (submerged || s.getFluidState().isEmpty()));
    }
    private static boolean place(StructureWorldAccess w,BlockPos p,BlockState block,boolean submerged) {
        return !w.isOutOfHeightLimit(p) && w.isValidForSetBlock(p) && replaceable(w,p,submerged)
            && w.setBlockState(p,block,Block.NOTIFY_LISTENERS);
    }
}

