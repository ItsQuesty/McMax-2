"""Build the McMax landmark templates and their biome-specific jigsaw placements."""
from pathlib import Path
import gzip
import json
import struct

ROOT = Path(__file__).resolve().parents[1] / "src/main/resources/data/mcmax2"
blocks = {}

def put(x,y,z,state):
    blocks[x,y,z] = state

def box(x0,y0,z0,x1,y1,z1,state):
    for x in range(x0,x1+1):
        for y in range(y0,y1+1):
            for z in range(z0,z1+1):
                put(x,y,z,state)

def string(value):
    data=value.encode()
    return struct.pack(">H",len(data))+data

def nbt(value):
    if isinstance(value,int): return 3,struct.pack(">i",value)
    if isinstance(value,str): return 8,string(value)
    if isinstance(value,list):
        parts=[nbt(item) for item in value]
        return 9,bytes([parts[0][0] if parts else 0])+struct.pack(">i",len(parts))+b"".join(v for _,v in parts)
    result=bytearray()
    for k,item in value.items():
        kind,payload=nbt(item)
        result+=bytes([kind])+string(k)+payload
    return 10,bytes(result)+b"\0"

def resource(folder,name,data):
    dest=ROOT/folder/(name+".json")
    dest.parent.mkdir(parents=True,exist_ok=True)
    dest.write_text(json.dumps(data,indent=2)+"\n")

def save(name,groups,salt):
    # Approach aprons can extend beyond the authored origin. Templates store nonnegative positions.
    min_x=min(0,min(x for x,y,z in blocks))
    min_z=min(0,min(z for x,y,z in blocks))
    layout={(x-min_x,y,z-min_z):state for (x,y,z),state in blocks.items()}
    states=sorted(set(layout.values()))
    palette=[]
    for state in states:
        block,_,props=state.partition("[")
        entry={"Name":"minecraft:"+block}
        if props: entry["Properties"]=dict(p.split("=") for p in props.rstrip("]").split(","))
        palette.append(entry)
    template=dict(DataVersion=3955,size=[max(p[i] for p in layout)+1 for i in range(3)],palette=palette,
                  blocks=[dict(pos=list(pos),state=states.index(state)) for pos,state in sorted(layout.items())],entities=[])
    dest=ROOT/"structure"/(name+".nbt")
    dest.parent.mkdir(parents=True,exist_ok=True)
    dest.write_bytes(gzip.compress(b"\x0a\x00\x00"+nbt(template)[1],mtime=0))
    catalog=(ROOT.parents[1]/"mcmax-biomes.tsv").read_text().splitlines()
    eligible=["mcmax2:"+row.split("|")[0] for row in catalog if not row.startswith("#") and row.split("|")[1] in groups]
    assert eligible
    key="mcmax2:"+name
    resource("worldgen/template_pool",name,dict(name=key,fallback="minecraft:empty",elements=[dict(weight=1,element=dict(
        element_type="minecraft:single_pool_element",location=key,processors="minecraft:empty",projection="rigid"))]))
    resource("worldgen/structure",name,dict(type="minecraft:jigsaw",biomes=eligible,step="surface_structures",spawn_overrides={},
        terrain_adaptation="beard_thin",start_pool=key,size=1,start_height={"absolute":-1},
        project_start_to_heightmap="WORLD_SURFACE_WG",max_distance_from_center=32,use_expansion_hack=False))
    spacing,separation=(20,10) if name=="headland_beacon" else (38,18)
    resource("worldgen/structure_set",name,dict(structures=[dict(structure=key,weight=1)],
        placement=dict(type="minecraft:random_spread",spacing=spacing,separation=separation,salt=salt)))
    blocks.clear()

# A stone bothy. The gable carries a slate stair roof, a masonry flue and a covered entrance.
box(1,0,1,9,0,7,"cobblestone")
box(2,1,2,8,4,6,"air")
for z in (1,7): box(1,1,z,9,4,z,"stone_bricks")
for x in (1,9): box(x,1,1,x,4,7,"cobblestone")
for x in (1,9):
    for z in (1,7): box(x,1,z,x,4,z,"stripped_spruce_log")
for x in (3,7): box(x,2,1,x,3,1,"glass_pane")
box(5,1,1,5,2,1,"air")
for z in range(9):
    y=4+min(z,8-z)
    for x in (1,9): box(x,4,z,x,y,z,"spruce_planks")
    box(0,y,z,10,y,z,"deepslate_tile_stairs[facing="+("south" if z<4 else "north")+"]" if z!=4 else "deepslate_tile_slab")
box(7,1,5,7,9,5,"bricks")
put(7,10,5,"brick_wall")
put(3,1,5,"crafting_table")
put(5,1,6,"spruce_stairs[facing=south]")
# The eaves shelter a lantern, shuttered windows and a dry stack of firewood.
put(5,1,1,"spruce_door[facing=north,half=lower]")
put(5,2,1,"spruce_door[facing=north,half=upper]")
put(5,0,0,"stone_brick_stairs[facing=south]")
for x in (2,4,6,8):put(x,2,0,"spruce_trapdoor[facing=north,open=true]")
put(6,3,0,"lantern[hanging=true]")
put(9,2,4,"glass")
box(10,1,4,10,1,6,"spruce_log[axis=z]")
put(7,1,4,"furnace[facing=north]")
# Keep the door passable when the terrace cuts into a hillside.
box(4,1,-3,6,3,0,"air")
box(4,0,-3,6,0,-1,"gravel")
put(5,0,-1,"andesite")
save("fell_bothy",{"upland","alpine","coldwood","boreal"},771901)

# A roofed reed-cutters' landing with a lower open deck, moorings and nets.
for z in (1,5):box(0,0,z,10,0,z,"stripped_spruce_log[axis=x]")
box(0,1,0,10,1,6,"spruce_planks")
for x in (0,6,10):
    for z in (0,6):box(x,0,z,x,2,z,"stripped_dark_oak_log")
for x in (1,6):
    for z in (1,5):box(x,1,z,x,5,z,"stripped_mangrove_log")
for z in range(7):
    box(0,5+min(z,6-z)//2,z,7,5+min(z,6-z)//2,z,"hay_block[axis=x]")
box(1,2,6,5,2,6,"spruce_fence")
put(2,2,4,"barrel");put(3,2,4,"composter");put(5,4,5,"cobweb")
save("reed_landing",{"river","lake"},771902)

# Broken aqueduct arcade. The staggered stone brackets leave three walk-through arches.
for x in (1,6,11,16):
    box(x-1,0,0,x+1,0,2,"cut_sandstone")
    box(x,1,0,x,4,2,"sandstone")
for x in (1,6,11):
    for dx in (1,4):box(x+dx,3,0,x+dx,4,2,"chiseled_sandstone")
    box(x+1,5,0,x+4,5,2,"smooth_sandstone")
box(0,5,0,16,5,2,"cut_sandstone")
for z in (0,2):box(0,6,z,14,6,z,"sandstone_slab")
put(16,5,1,"air");put(0,1,2,"dead_bush")
for pier in (1,6,11):
    box(pier+1,1,-1,pier+4,2,3,"air")
    box(pier+2,0,-1,pier+3,0,3,"sandstone")
save("sunworn_aqueduct",{"arid","steppe"},771903)


# A fieldstone charcoal kiln with a low draw arch, vent and split-wood ricks.
for y,radius in enumerate((4.1,4.0,3.8,3.2,2.7,1.8)):
    for x in range(9):
        for z in range(9):
            d=(x-4)**2+(z-4)**2
            if (radius-1.2)**2<=d<=radius**2:
                put(x,y,z,"mossy_cobblestone" if (x+3*z+y)%5==0 else "cobblestone")
            elif d<(radius-1.2)**2:put(x,y,z,"air")
box(3,0,0,5,1,2,"air")
box(3,2,1,5,2,1,"stone_bricks")
box(3,0,3,5,0,5,"blackstone");put(4,6,4,"stone_brick_wall")
for x in (10,11,12):
    box(x,0,3,x,0,7,"spruce_log[axis=z]")
box(11,1,3,11,1,7,"spruce_log[axis=z]")
save("woodcutters_kiln",{"boreal","wood","grass","jungle"},771904)

# An open-sided headland beacon with an accessible stair, a lantern and a copper hood.
box(0,0,0,6,0,6,"andesite")
for y in range(1,9):
    for x in range(1,6):
        for z in range(1,6):
            if x in (1,5) or z in (1,5):
                put(x,y,z,"tuff_bricks" if y in (3,7) else ("cracked_stone_bricks" if (x+y+z)%7==0 else "stone_bricks"))
            else: put(x,y,z,"air")
box(3,1,1,3,2,1,"air")
for y in range(1,10):put(4,y,3,"ladder[facing=west]")
for y in (4,6):put(3,y,1,"iron_bars")
box(0,9,0,6,9,6,"stone_brick_slab");put(4,9,3,"ladder[facing=west]")
for x in (1,5):
    for z in (1,5):box(x,10,z,x,12,z,"dark_oak_fence")
box(0,13,0,6,13,6,"weathered_cut_copper_slab")
box(1,14,1,5,14,5,"weathered_cut_copper_slab")
box(2,15,2,4,15,4,"oxidized_cut_copper_slab")
put(3,12,3,"chain");put(3,11,3,"lantern[hanging=true]")
save("headland_beacon",{"coldcoast","coast","warmcoast"},771905)
