"""Build the editable Watershed Light shader ZIP from the official MakeUp 9.6 archive."""
import argparse
import hashlib
import re
from pathlib import Path
from zipfile import ZIP_DEFLATED, ZipFile, ZipInfo


def replace_once(source, old, new):
    if old not in source:
        raise ValueError(f"Missing upstream shader text: {old}")
    return source.replace(old, new, 1)


def build(base, target):
    expected = ("fa7af14ac14bd77bc1c5d8abf5243e9f3dae08777272790de62b9f388db2f538"
                "3f8b00c61da358a356a43635afb7cab80ea7196ffd3a97e22d3184b76e9f3fd3")
    if hashlib.sha512(base.read_bytes()).hexdigest() != expected:
        raise ValueError("Expected the official MakeUp Ultra Fast 9.6 ZIP (Modrinth t4YRxQug)")
    with ZipFile(base) as source:
        files = {name: source.read(name) for name in source.namelist() if not name.endswith("/")}
    settings = {
        "WATER_COLOR_SOURCE": "1", "WATER_ABSORPTION": "0.08",
        "WATER_TURBULENCE": "1.75", "AO_STRENGTH": "0.55",
        "NIGHT_BRIGHT": "0.50", "VOL_LIGHT": "2", "V_CLOUDS": "0",
    }

    def read(name):
        return files[name].decode("utf-8").replace("\r\n", "\n")

    def write(name, text):
        files[name] = text.encode("utf-8")

    config = "shaders/lib/config.glsl"
    text = read(config)
    for key, value in settings.items():
        text, count = re.subn(rf"(?m)^(#define {key} )\S+", rf"\g<1>{value}", text)
        if count != 1:
            raise ValueError(key)
    write(config, text)

    props = "shaders/shaders.properties"
    text = replace_once(read(props), "vec2(pixelSizeX, pixelSizeY) * 0.51",
                        "vec2(pixelSizeX * 0.51, pixelSizeY * 0.51)")
    medium = next(line for line in text.splitlines() if line.startswith("profile.medium="))
    profile = medium.replace("profile.medium=", "profile.watershed=")
    for key, value in settings.items():
        if f"{key}=" in profile:
            profile = re.sub(rf"\b{key}=\S+", f"{key}={value}", profile)
        else:
            profile += f" {key}={value}"
    cumulus = profile.replace("profile.watershed=", "profile.watershed_cumulus=").replace("V_CLOUDS=0", "V_CLOUDS=1")
    exploration = profile.replace("profile.watershed=", "profile.watershed_exploration=")
    for key, value in {"AO": "0", "VOL_LIGHT": "0", "SHADOW_DISTANCE_SLIDER": "0", "BLOOM_SAMPLES": "2.0"}.items():
        exploration = re.sub(rf"\b{key}=\S+", f"{key}={value}", exploration)
    write(props, text.replace(medium, "\n".join((profile, cumulus, exploration, medium))))
    lang = "shaders/lang/en_US.lang"
    write(lang, read(lang) + "\nprofile.watershed=Watershed Light\nprofile.watershed_cumulus=Watershed Cumulus\n"
          "profile.watershed_exploration=Watershed Exploration\n")

    blocks = "shaders/block.properties"
    text = replace_once(read(blocks), "block.10031 = ",
                        "block.10031 = mcmax2:little_bluestem mcmax2:wild_oats mcmax2:cottongrass mcmax2:fireweed mcmax2:woodland_bluebell mcmax2:prairie_sage mcmax2:cattail mcmax2:wild_leek mcmax2:wild_ginger mcmax2:arctic_poppy mcmax2:sea_lettuce mcmax2:silver_lupine mcmax2:meadowsweet mcmax2:sword_fern mcmax2:red_heliconia mcmax2:sea_oats mcmax2:blooming_yucca mcmax2:foxglove mcmax2:wild_taro mcmax2:wild_garlic mcmax2:river_pondweed mcmax2:abyssal_kelp mcmax2:luminous_sea_fan mcmax2:red_kelp mcmax2:glowing_sea_pen mcmax2:wild_mint mcmax2:wild_onion mcmax2:fiddlehead_fern mcmax2:wild_lavender mcmax2:golden_goldenrod mcmax2:glacier_lily mcmax2:lady_slipper_orchid mcmax2:desert_ocotillo ")
    text = replace_once(text, "block.10032 = ",
                        "block.10032 = mcmax2:heather mcmax2:tufted_saxifrage mcmax2:marsh_marigold mcmax2:desert_marigold mcmax2:sea_thrift mcmax2:alpine_edelweiss mcmax2:golden_chanterelle mcmax2:morel_mushroom mcmax2:bog_myrtle mcmax2:desert_agave mcmax2:rock_lichen mcmax2:cloud_orchid mcmax2:arctic_willow mcmax2:cloudberry_bush mcmax2:bilberry_bush mcmax2:prickly_pear mcmax2:wild_fig_bush mcmax2:wild_blackberry_bush mcmax2:crowberry_bush mcmax2:sea_anemone mcmax2:abyssal_tube_worm mcmax2:river_moss_mat mcmax2:brain_sponge mcmax2:porcini_mushroom mcmax2:elderberry_bush mcmax2:cranberry_bush mcmax2:alpine_gentian mcmax2:duckweed mcmax2:water_lotus mcmax2:water_hyacinth mcmax2:starfish_cluster ")
    text = replace_once(text, "block.10090 = ",
                        "block.10090 = mcmax2:luminous_sea_fan mcmax2:glowing_sea_pen mcmax2:abyssal_tube_worm mcmax2:abyssal_kelp mcmax2:hydrothermal_vent mcmax2:volcanic_fumarole ")
    text = replace_once(text, "block.10400 = ", "block.10400 = mcmax2:ship_anchor ")
    text = replace_once(text, "block.10410 = ", "block.10410 = mcmax2:salt_crust ")
    text = replace_once(text, "block.10440 = ", "block.10440 = mcmax2:canvas_sail ")
    write(blocks, replace_once(text, "#if MC_VERSION >= 11300", """#if MC_VERSION >= 11300
  block.10421 = mcmax2:fieldstone mcmax2:dolomite minecraft:calcite minecraft:stone minecraft:andesite minecraft:tuff
  block.10422 = minecraft:blue_ice minecraft:packed_ice"""))

    water = "shaders/lib/water.glsl"
    text = replace_once(read(water),
        """        if ( // Is outside screen space
            screenMarchPos.x < 0.0 ||
            screenMarchPos.x > 1.0 ||
            screenMarchPos.y < 0.0 ||
            screenMarchPos.y > 1.0 ||
            screenMarchPos.z < 0.0
        ) {
            outOfEyeFlag = true;
        }""",
        """        if ( // Is outside screen space
            screenMarchPos.x < 0.0 ||
            screenMarchPos.x > 1.0 ||
            screenMarchPos.y < 0.0 ||
            screenMarchPos.y > 1.0 ||
            screenMarchPos.z < 0.0
        ) {
            outOfEyeFlag = true;
            break;
        }""")
    text = replace_once(text,
        """    vec2 wave_1 =
        texture2D(noisetex, ((pos.xy - pos.z * 0.2) * 0.05) + vec2(speed, speed)).rg;
    wave_1 = wave_1 - .5;
    vec2 wave_2 =
        texture2D(noisetex, ((pos.xy - pos.z * 0.2) * 0.03125) - speed).rg;
    wave_2 = wave_2 - .5;
    vec2 wave_3 =
        texture2D(noisetex, ((pos.xy - pos.z * 0.2) * 0.125) + vec2(speed, -speed)).rg;
    wave_3 = wave_3 - .5;
    wave_3 *= 0.66;

    vec2 partialWave = wave_1 + wave_2 + wave_3;""",
        """    // As ripples shrink below a pixel, converge on the same swell used by DH and skip distant detail fetches.
    float rippleDetail = 1.0 - smoothstep(24.0, 112.0, -fragposition.z);
    vec2 wave_2 =
        texture2D(noisetex, ((pos.xy - pos.z * 0.2) * 0.03125) - speed).rg - .5;
    vec2 partialWave = wave_2;
    if (rippleDetail > 0.001) {
        vec2 wave_1 =
            texture2D(noisetex, ((pos.xy - pos.z * 0.2) * 0.05) + vec2(speed, speed)).rg - .5;
        vec2 wave_3 =
            (texture2D(noisetex, ((pos.xy - pos.z * 0.2) * 0.125) + vec2(speed, -speed)).rg - .5) * 0.66;
        partialWave += (wave_1 + wave_3) * rippleDetail;
    }""")
    guard = """// Keep foreground banks from bleeding into the refracted streambed.
        if (earth_distance < water_distance) {
            pos = gl_FragCoord.xy * vec2(pixelSizeX, pixelSizeY);
            earth_distance = water_distance;
        }
        """
    thickness = "water_absortion = earth_distance - water_distance;"
    refraction_tail = """        water_absortion = earth_distance - water_distance;
        water_absortion *= water_absortion;
        water_absortion = (1.0 / -((water_absortion * WATER_ABSORPTION) + 1.125)) + 1.0;
    } else {
        water_absortion = 0.0;
    }

    return mix(texture2D(gaux1, pos.xy).rgb, color, water_absortion);"""
    refraction_new = """        float bed_depth = earth_distance - water_distance;
        water_absortion = bed_depth;
        water_absortion *= water_absortion;
        water_absortion = (1.0 / -((water_absortion * WATER_ABSORPTION) + 1.125)) + 1.0;

        vec3 refractedBed = texture2D(gaux1, pos.xy).rgb;
        // Sunlit shallow-water caustics on riverbeds, sandbars, and reefs (near camera only)
        float causticFade = (1.0 - smoothstep(18.0, 56.0, -fragpos.z))
            * smoothstep(0.06, 0.55, bed_depth) * (1.0 - smoothstep(3.8, 12.0, bed_depth))
            * visibleSky * (1.0 - rainStrength * 0.75)
            * smoothstep(0.18, 0.72, max(directLightColor.r, directLightColor.g));
        if (causticFade > 0.005) {
            float cSpeed = frameTimeCounter * 0.022;
            vec2 cUv = worldposition.xz * 0.065;
            float n1 = texture2D(noisetex, cUv + vec2(cSpeed, cSpeed * 0.65)).r;
            float n2 = texture2D(noisetex, cUv * 1.37 - vec2(cSpeed * 0.85, -cSpeed * 0.55)).g;
            float caustic = smoothstep(0.54, 0.94, 1.0 - abs(n1 - n2) * 2.2);
            refractedBed *= 1.0 + directLightColor * (caustic * causticFade * 0.38);
        }
        float shoreFoam = 0.0;
        float foamDist = 1.0 - smoothstep(16.0, 44.0, -fragpos.z);
        if (foamDist > 0.01 && bed_depth < 0.26) {
            float foamNoise = texture2D(noisetex, worldposition.xz * 0.14 + vec2(frameTimeCounter * 0.015)).r;
            shoreFoam = (1.0 - smoothstep(0.0, 0.26, bed_depth)) * foamDist
                * smoothstep(0.38, 0.82, foamNoise) * 0.16 * visibleSky;
        }
        return mix(refractedBed, color, water_absortion) + vec3(shoreFoam) * max(vec3(0.35), directLightColor + omniLight);
    }

    return texture2D(gaux1, pos.xy).rgb;"""
    write(water, replace_once(text, refraction_tail, guard + refraction_new))
    distant = "shaders/lib/water_dh.glsl"
    dh = replace_once(read(distant), "vec3(partialWave, WATER_TURBULENCE)",
                      "vec3(partialWave, WATER_TURBULENCE * (1.0 - 0.6 * rainStrength * visibleSky))")
    write(distant, replace_once(dh, "water_absortion = (earth_distance - water_distance) * 0.5;",
                                guard + thickness))

    composite = "shaders/common/composite_fragment.glsl"
    write(composite, replace_once(read(composite), "float waterAbsorption = clamp", """// Scattered daylight reveals submerged plants along sunlit shelves.
        float shelfLight = smoothstep(12.0, 130.0, eyeBrightSmoothFloat.y)
            * smoothstep(0.18, 0.72, max(directLightColor.r, directLightColor.g));
        blockColor.rgb *= vec3(1.0) + vec3(0.22, 0.34, 0.32) * shelfLight;
        float waterAbsorption = clamp"""))
    fragment = "shaders/common/solid_blocks_fragment.glsl"
    write(fragment, replace_once(read(fragment), "blockColor.a *= .5;", """// Blue rain streaks take on the local light; white snow keeps its opacity.
        float rainChroma = smoothstep(0.03, 0.22, blockColor.b - blockColor.r);
        blockColor.rgb = mix(blockColor.rgb, vec3(block_luma), 0.78 * rainChroma);
        blockColor.a *= mix(0.5, 0.34, rainChroma);"""))

    # DH's surface mesh can omit caves. Fade a native face only when both ends of
    # the sightline have outdoor skylight. Block light and night vision are unrelated.
    for material, threshold in (("solid", "umbral"), ("water", "draw_umbral")):
        for stage in ("vertex", "fragment"):
            name = f"shaders/common/{material}_blocks_{stage}.glsl"
            marker = "varying float frogAdjust;"
            text = replace_once(read(name), marker, marker + """
#ifdef DISTANT_HORIZONS
    varying float watershedOutdoorFade;
#endif""")
            if stage == "fragment":
                text = replace_once(text, f"if({threshold} > dither)",
                                    f"if(min({threshold}, 1.0) * watershedOutdoorFade > dither)")
            write(name, text)

    # Give PositionTexColor billboards (Tornado vortices, 3D wind-slanted rain sheets, unlit particles)
    # a clean translucent pass with no stale torch lightmap and no colortex2 square stamping, while
    # preserving explicit gbuffers_textured_lit shaders so cave/night lit particles still respect lightmaps!
    lit_overworld_vsh = """#version 120
#define GBUFFER_TEXTURED
#include "/common/solid_blocks_vertex.glsl"
"""
    lit_overworld_fsh = """#version 120
#extension GL_ARB_shader_texture_lod : enable
#define GBUFFER_TEXTURED
#include "/common/solid_blocks_fragment.glsl"
"""
    lit_generic_vsh = """#version 120
#define USE_BASIC_SH
#ifdef USE_BASIC_SH
    #define UNKNOWN_DIM
#endif
#define GBUFFER_TEXTURED
#include "/common/solid_blocks_vertex.glsl"
"""
    lit_generic_fsh = """#version 120
#extension GL_ARB_shader_texture_lod : enable
#define USE_BASIC_SH
#ifdef USE_BASIC_SH
    #define UNKNOWN_DIM
#endif
#define GBUFFER_TEXTURED
#include "/common/solid_blocks_fragment.glsl"
"""
    write("shaders/world0/gbuffers_textured_lit.vsh", lit_overworld_vsh)
    write("shaders/world0/gbuffers_textured_lit.fsh", lit_overworld_fsh)
    write("shaders/gbuffers_textured_lit.vsh", lit_generic_vsh)
    write("shaders/gbuffers_textured_lit.fsh", lit_generic_fsh)

    textured_vsh = """#version 120
varying vec2 texcoord;
varying vec4 tintColor;
void main() {
    gl_Position = ftransform();
    texcoord = (gl_TextureMatrix[0] * gl_MultiTexCoord0).xy;
    tintColor = gl_Color;
}
"""
    textured_fsh = """#version 120
uniform sampler2D tex;
varying vec2 texcoord;
varying vec4 tintColor;
void main() {
    vec4 blockColor = texture2D(tex, texcoord) * tintColor;
    if (blockColor.a < 0.012) {
        discard;
    }
    /* DRAWBUFFERS:1 */
    gl_FragData[0] = clamp(blockColor, vec4(0.0), vec4(1.0));
}
"""
    for rel in ("shaders/world0/gbuffers_textured.vsh", "shaders/gbuffers_textured.vsh"):
        write(rel, textured_vsh)
    for rel in ("shaders/world0/gbuffers_textured.fsh", "shaders/gbuffers_textured.fsh"):
        write(rel, textured_fsh)

    # Keep translucent weather/tornado billboards (GBUFFER_TEXTURED / GBUFFER_WEATHER) out of the DH dither
    # discard AND discard fully-transparent quad corners so they never stamp solid squares into colortex2!
    solid_frag = "shaders/common/solid_blocks_fragment.glsl"
    sf = read(solid_frag)
    sf = replace_once(sf,
        "#if defined DISTANT_HORIZONS && !defined GBUFFER_BEACONBEAM",
        "#if defined DISTANT_HORIZONS && !defined GBUFFER_BEACONBEAM && !defined GBUFFER_TEXTURED && !defined GBUFFER_WEATHER")
    sf = replace_once(sf,
        "    #if defined GBUFFER_ENTITIES\n        vec4 originalEntityColor = blockColor;",
        """    #if defined GBUFFER_TEXTURED || defined GBUFFER_WEATHER
        if (blockColor.a < 0.025) {
            discard;
        }
    #endif

    #if defined GBUFFER_ENTITIES
        vec4 originalEntityColor = blockColor;""")
    write(solid_frag, sf)

    fog = "shaders/src/fog_vertex.glsl"
    write(fog, read(fog) + """
#if !defined THE_END && !defined NETHER && !defined UNKNOWN_DIM
    // The fog texture contains the rendered skyline. Keep it off unlit cave faces.
    frogAdjust *= smoothstep(0.06, 0.70, visibleSky);
    #if defined GBUFFER_TEXTURED
        // Preserve rich storm/tornado puff shading instead of washing translucent vortices into flat sky fog
        frogAdjust *= 0.30;
    #endif
    #ifdef DISTANT_HORIZONS
        // Decide DH fade strictly from camera skylight (never per-face visibleSky), so dark underground caves
        // and shaded undersides discard uniformly with sunlit surface blocks instead of X-raying through DH terrain.
        watershedOutdoorFade = smoothstep(0.20, 0.70, eyeBrightSmoothFloat.y / 240.0);
    #endif
#elif defined DISTANT_HORIZONS
    watershedOutdoorFade = 1.0;
#endif
""")

    # StormSky's haze sphere and MountainSky's ridge ribbons occupy a shell inside the
    # vanilla celestial geometry. MakeUp ordinarily discards their vertex colors as non-stars.
    sky_vertex = "shaders/common/skybasic_vertex.glsl"
    sky_fragment = "shaders/common/skybasic_fragment.glsl"
    declaration = "varying vec4 star_data;"
    layers = declaration + "\nvarying vec4 watershedAtmosphere;"
    sky = replace_once(read(sky_vertex), declaration, layers)
    sky = replace_once(sky, "void main() {", """void main() {
    float shellRadius = length(gl_Vertex.xyz);
    watershedAtmosphere = (abs(shellRadius - 72.0) < 0.5 ||
        abs(shellRadius - 76.0) < 0.8 ||
        (shellRadius >= 79.9 && shellRadius < 96.0 && gl_Color.a < 0.999))
        ? gl_Color : vec4(0.0);""")
    write(sky_vertex, sky)
    sky = replace_once(read(sky_fragment), declaration, layers)
    output = '#include "/src/writebuffers.glsl"'
    write(sky_fragment, replace_once(sky, output, """if (watershedAtmosphere.a > 0.0) {
        blockColor = watershedAtmosphere;
    }
    """ + output))

    sky_clouds = "shaders/common/skytextured_vertex.glsl"
    position = "gl_Position = gl_ModelViewProjectionMatrix * gl_Vertex;"
    write(sky_clouds, replace_once(read(sky_clouds), position, """// McMax's cloud atlas is drawn within 84 blocks. Preserve its internal
    // shadows; only the sun and moon need the celestial brightness multiplier.
    if (dot(gl_Vertex.xyz, gl_Vertex.xyz) < 85.0 * 85.0)
        sky_luma_correction = 1.0;
    """ + position))

    vertex = "shaders/common/solid_blocks_vertex.glsl"
    write(vertex, replace_once(read(vertex), "if(mc_Entity.x == ENTITY_SAND)", """if (mc_Entity.x == 10421.0) {
            // Rain collects on open ledges. Shaded cave rock retains its dry response.
            float upFace = clamp((mat3(gbufferModelViewInverse) * normal).y, 0.0, 1.0);
            float film = rainStrength * smoothstep(0.78, 0.99, visibleSky) * mix(0.10, 1.0, upFace);
            glossPower = mix(5.0, 42.0, film);
            glossFactor = mix(0.24, 2.2, film);
            lumaPower = mix(2.0, 0.75, film);
        } else if (mc_Entity.x == 10422.0) {
            // Broad glacial glints retain the visible milky bands of Watershed 32.
            glossPower = 25.0;
            glossFactor = 1.55;
            lumaPower = 1.15;
        } else if(mc_Entity.x == ENTITY_SAND)"""))

    write("WATERSHED.txt", """Watershed Light, McMax 2 edition, 2026-11-19
Based on MakeUp - Ultra Fast 9.6 by Javier Garduño and contributors.
https://modrinth.com/shader/makeup-ultra-fast-shaders/version/t4YRxQug
The editable shader sources are included under shaders/. Original license and credits accompany them.
Modifications under the same GNU LGPL v3: Watershed profile, biome-tinted water, optical
depth and waves including Distant Horizons, rain color, ambient and night lighting, native
plant assignments, ice/wet rock lighting, McMax skyline and storm shading, and
Iris-compatible temporal antialiasing offsets.
""")
    target.parent.mkdir(parents=True, exist_ok=True)
    with ZipFile(target, "w") as archive:
        for name, data in sorted(files.items()):
            archive.writestr(ZipInfo(name, date_time=(2026, 11, 19, 0, 0, 0)), data, ZIP_DEFLATED)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("base", type=Path)
    args = parser.parse_args()
    build(args.base, Path(__file__).resolve().parents[1] /
          "pack/overrides/shaderpacks/McMax-Watershed-Light.zip")
