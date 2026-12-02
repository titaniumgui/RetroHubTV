"""Generates ExtraSystems.kt: every RetroArch system not already hand-written in SystemPresets.

Columns: database | display name | folder names | file types | file types that identify it alone | cores (best first)
Core display names come from RetroArch's .info files. Edit TABLE, then run:
    python tools/gen_systems.py <RetroArch>/info app/src/main/java/com/retrohub/tv/data/ExtraSystems.kt
"""
import os, re, sys

TABLE = """
Amstrad - CPC|Amstrad CPC|cpc,amstradcpc|dsk,sna,cdt,voc,cpr,tap,zip,m3u|cdt|cap32,crocods
Amstrad - GX4000|Amstrad GX4000|gx4000|cpr,dsk,zip|cpr|cap32
Apple - II|Apple II|apple2,appleii|dsk,do,po,nib,woz,2mg,hdv,zip,m3u|woz,2mg|applewin
Arduboy Inc - Arduboy|Arduboy|arduboy|hex,arduboy,zip|arduboy|ardens,arduous
Atari - 5200|Atari 5200|atari5200,a5200,5200|a52,bin,car,xex,atr,zip,7z|a52|a5200,atari800
Atari - 7800|Atari 7800|atari7800,a7800,7800|a78,bin,cdf,zip,7z|a78|prosystem
Atari - 8-bit Family|Atari 8-bit|atari8bit,atari800,a800,atarixl,atarixe|xfd,atr,dcm,cas,atx,car,rom,com,xex,bin,zip,m3u|atr,atx|atari800
Atari - Jaguar|Atari Jaguar|jaguar,atarijaguar|j64,jag,rom,abs,cof,bin,prg,zip,7z|j64,jag|virtualjaguar
Atari - Jaguar CD|Atari Jaguar CD|jaguarcd,atarijaguarcd|cue,cdi,chd||virtualjaguar
Atari - Lynx|Atari Lynx|lynx,atarilynx|lnx,lyx,o,zip,7z|lnx,lyx|handy,mednafen_lynx,holani,gearlynx
Atari - ST|Atari ST|atarist,atariste|st,msa,stx,dim,ipf,m3u,zip|msa,stx|hatari,hatarib
Atomiswave|Atomiswave|atomiswave|zip,7z,chd,bin,lst,dat||flycast
Bally - Astrocade|Bally Astrocade|astrocade|||
BK-0010/BK-0011|BK-0010 / BK-0011|bk0010,bk0011|bin||bk
CHIP-8|CHIP-8|chip8|ch8,sc8,xo8,zip|ch8,sc8,xo8|jaxe
Coleco - ColecoVision|ColecoVision|colecovision,coleco|col,rom,bin,cv,zip,7z|col|gearcoleco,bluemsx,jollycv
Commodore - 64|Commodore 64|c64,commodore64|d64,t64,x64,p00,d71,d80,d81,d82,g64,tap,prg,crt,bin,m3u,vsf,nib,zip|d64,t64,d81,g64|vice_x64,vice_x64sc,frodo
Commodore - Amiga|Commodore Amiga|amiga,commodoreamiga|adf,ipf,adz,dms,hdf,lha,uae,m3u,rp9,zip,7z|adf,adz,dms,hdf|puae,puae2021,uae4arm,amiberry,fsuae
Commodore - CD32|Amiga CD32|cd32,amigacd32|cue,ccd,iso,chd,m3u,nrg,mds||puae,puae2021,uae4arm,amiberry
Commodore - CDTV|Commodore CDTV|cdtv|cue,ccd,iso,chd,m3u,nrg,mds||puae,puae2021,uae4arm,amiberry
Commodore - PET|Commodore PET|commodorepet,cbmpet|d64,prg,tap,t64,p00,zip,m3u||vice_xpet
Commodore - Plus-4|Commodore Plus/4|plus4,commodoreplus4|d64,prg,tap,crt,t64,bin,zip,m3u||vice_xplus4
Commodore - VIC-20|Commodore VIC-20|vic20,commodorevic20|d64,prg,tap,crt,t64,a0,20,40,60,bin,rom,zip,m3u||vice_xvic
DOOM|Doom|doom|wad,iwad,pk3,ipk3,pk7||prboom,uzdoom
DOS|MS-DOS|dos,msdos|dosz,zip,7z,iso,cue,chd,conf,m3u|dosz|dosbox_pure,dosbox_core,dosbox
Duke Nukem 3D|Duke Nukem 3D|dukenukem3d,duke3d|grp||eduke32
Emerson - Arcadia 2001|Arcadia 2001|arcadia2001|bin,tvc||amiarcadia
Enterprise - 128|Enterprise 128|enterprise128|img,dsk,tap,cas,cdt,tzx||ep128emu_core
Epoch - Super Cassette Vision|Super Cassette Vision|supercassettevision,scv|cart,bin,rom,zip||emuscv
Fairchild - Channel F|Fairchild Channel F|channelf,fairchildchannelf|bin,chf,zip|chf|freechaf
Fujitsu - FM Towns|FM Towns|fmtowns|cue,chd,iso,d77,d88,hdm,xdf,bin,m3u||geartowns
Funtech - Super Acan|Super A'Can|superacan,supracan|bin,zip,7z||v_bear
GCE - Vectrex|Vectrex|vectrex|vec,bin,zip,7z|vec|vecx
HBMAME|Arcade (HBMAME)|hbmame|zip,7z,chd||hbmame
Handheld Electronic Game|Handheld Electronic Games|gameandwatch,gw,handheldelectronicgame|mgw,zip|mgw|gw
Infocom - Z-Machine|Z-Machine|zmachine,infocom|z1,z3,dat|z3|mojozork
LowRes NX|LowRes NX|lowresnx|nx|nx|lowresnx
Lutro|Lutro|lutro|lutro,love|lutro|lutro
MAME|Arcade (MAME)|mamecurrent,mamearcade|zip,7z,chd||mame,mamearcade
MAME 2000|Arcade (MAME 2000)|mame2000|zip||mame2000
MAME 2003|Arcade (MAME 2003)|mame078|zip||mame2003
MAME 2010|Arcade (MAME 2010)|mame2010|zip||mame2010
MAME 2015|Arcade (MAME 2015)|mame2015|zip,7z||mame2015
MAME 2016|Arcade (MAME 2016)|mame2016|zip,7z||mame2016
Magnavox - Odyssey2|Odyssey 2|odyssey2,magnavoxodyssey2|bin,zip||o2em
Mattel - Intellivision|Intellivision|intellivision,mattelintellivision|int,intv,bin,rom,zip|int,intv|freeintv
MicroW8|MicroW8|microw8|uw8,wasm|uw8|uw8
Microsoft - MSX|MSX|msx,msx1|rom,mx1,dsk,cas,m3u,zip,7z|mx1|bluemsx,fmsx
Microsoft - MSX2|MSX2|msx2|rom,mx2,dsk,cas,m3u,zip,7z|mx2|bluemsx,fmsx
Microsoft - Xbox|Xbox|xbox,originalxbox|iso,xiso,chd||xemu,directxbox
Microsoft - Xbox 360|Xbox 360|xbox360|iso,xex,zar,m3u||xenia_edge,parallel_xbox360
Mobile - J2ME|Java ME|j2me|jar,jad,kjx||freej2me_plus,freej2me,squirreljme
NEC - PC Engine CD - TurboGrafx-CD|PC Engine CD|pcenginecd,pcecd,tgcd,turbografxcd|cue,chd,ccd,toc,m3u||mednafen_pce_fast,mednafen_pce,geargrafx
NEC - PC Engine SuperGrafx|SuperGrafx|supergrafx,sgfx|sgx,pce,cue,chd,zip,7z|sgx|mednafen_supergrafx,mednafen_pce,geargrafx
NEC - PC-98|PC-98|pc98,necpc98|d98,98d,fdi,fdd,2hd,tfd,d88,hdm,xdf,hdi,thd,nhd,hdd,cmd,zip|d98,hdi|np2kai,nekop2
NEC - PC-88|PC-88|pc88,pc8801,pc8001|d88,u88,m3u|u88|quasi88
NEC - PC-FX|PC-FX|pcfx|cue,ccd,toc,chd||mednafen_pcfx
Nintendo - Family Computer Disk System|Famicom Disk System|fds,famicomdisksystem|fds,qd,zip,7z||fceumm,nestopia,mesen
Nintendo - GameCube|GameCube|gamecube,gc,ngc2|iso,gcm,gcz,rvz,ciso,wia,elf,dol,tgc,m3u|gcm|dolphin
Nintendo - Nintendo 3DS|Nintendo 3DS|3ds,n3ds,nintendo3ds|3ds,3dsx,cci,cxi,app,axf|3ds,3dsx,cci,cxi|azahar,citra,panda3ds
Nintendo - Nintendo 64DD|Nintendo 64DD|64dd,n64dd|ndd,n64,z64,zip|ndd|parallel_n64
Nintendo - Nintendo DSi|Nintendo DSi|dsi,nintendodsi|nds,dsi,ids,zip|dsi|melondsds,melonds
Nintendo - Pokemon Mini|Pokemon Mini|pokemonmini,pokemini|min,zip|min|pokemini
Nintendo - Satellaview|Satellaview|satellaview,bsx|bs,sfc,smc,zip|bsx|snes9x,bsnes
Nintendo - Sufami Turbo|Sufami Turbo|sufami,sufamiturbo|st,sfc,smc,zip||snes9x,bsnes
Nintendo - Virtual Boy|Virtual Boy|virtualboy,vb,nintendovirtualboy|vb,vboy,bin,zip,7z|vb,vboy|mednafen_vb
Nintendo - Wii|Wii|wii,nintendowii|iso,wbfs,rvz,gcz,ciso,wia,wad,elf,dol,m3u|wbfs|dolphin
Nintendo - Wii U|Wii U|wiiu|wud,wux,wua,rpx|wud,wux,wua,rpx|cemu
PICO-8|PICO-8|pico8|p8,png|p8|fake08,retro8
Philips - CD-i|Philips CD-i|cdi,philipscdi|chd,cue,iso,bin||same_cdi,cdi2015
Philips - P2000T|Philips P2000T|p2000t|cas||m2000
Philips - Videopac+|Videopac+|videopac,videopacplus|bin,zip||o2em
PuzzleScript|PuzzleScript|puzzlescript|pz,pzp|pzp|puzzlescript
Quake|Quake|quake,quake1|pak||tyrquake
Quake II|Quake II|quake2,quakeii|pak||vitaquake2
Quake III|Quake III|quake3,quakeiii|pk3||vitaquake3
RPG Maker|RPG Maker|rpgmaker,easyrpg|ldb,easyrpg,zip,lzh|easyrpg|easyrpg,mkxp-z
SAM coupe|SAM Coupe|samcoupe|dsk,mgt,sbt,sad|sad|simcp
SNK - Neo Geo|Neo Geo|neogeo,neogeoaes,neogeomvs|neo,zip,7z|neo|fbneo,geolith
SNK - Neo Geo CD|Neo Geo CD|neogeocd,neocd|cue,chd||neocd
ScummVM|ScummVM|scummvm|scummvm|scummvm|scummvm
Sega - 32X|Sega 32X|32x,sega32x,mega32x|32x,bin,md,zip,7z,chd,cue|32x|picodrive
Sega - Model 3|Sega Model 3|model3|zip,7z||supermodel
Sega - Naomi|Sega Naomi|naomi|zip,7z,chd,lst,bin,dat||flycast
Sega - Naomi 2|Sega Naomi 2|naomi2|zip,7z,chd,lst,bin,dat||flycast
Sega - PICO|Sega Pico|segapico|md,bin,zip,7z||picodrive,genesis_plus_gx
Sega - SG-1000|Sega SG-1000|sg1000|sg,bin,zip,7z|sg|genesis_plus_gx,gearsystem,bluemsx
Sega - ST-V|Sega ST-V|stv,segastv|zip,chd,cue||kronos
Sharp - X1|Sharp X1|x1,sharpx1|dx1,2d,2hd,tfd,d88,hdm,xdf,tap,cmd,zip|dx1|x1
Sharp - X68000|Sharp X68000|x68000,x68k|dim,img,d88,hdm,dup,2hd,xdf,hdf,cmd,m3u,zip||px68k
Sinclair - ZX 81|ZX81|zx81|p,tzx,t81,zip|t81|81
Sinclair - ZX Spectrum|ZX Spectrum|zxspectrum,spectrum,zx|tap,tzx,z80,rzx,scl,trd,dsk,dck,sna,szx,zip,m3u|tzx,z80,szx,rzx|fuse
Sony - PlayStation 3|PlayStation 3|ps3,playstation3|iso,pkg,self,elf||rpcs3
Sony - PlayStation 4|PlayStation 4|ps4,playstation4|pkg||parallel_ps4
Sony - PlayStation Vita|PlayStation Vita|psvita,vita|vpk,pkg,zip|vpk|vita3k
Spectravideo - SVI-318 - SVI-328|Spectravideo|svi,spectravideo|rom,ri,dsk,cas,m3u||bluemsx
TIC-80|TIC-80|tic80|tic|tic|tic80
The 3DO Company - 3DO|3DO|3do,panasonic3do|iso,chd,cue,bin||opera
Thomson - MOTO|Thomson MO/TO|thomson,thomsonmoto,moto|fd,sap,k7,m7,m5,rom|k7|theodore
Tiger - Game.com|Game.com|gamecom,tigergamecom|tgc,bin,zip||cubspielecom
Uzebox|Uzebox|uzebox|uze,zip|uze|uzem
VM Labs - NUON|Nuon|nuon|nuon,cof,iso,img,chd|nuon|nuance
Videoton - TV-Computer|Videoton TV-Computer|tvcomputer,videoton|img,dsk,tap,cas||ep128emu_core
Vircon32|Vircon32|vircon32|v32|v32|vircon32
WASM-4|WASM-4|wasm4|wasm||wasm4
Watara - Supervision|Supervision|supervision,watarasupervision|sv,bin,zip|sv|potator
Dingoo A320|Dingoo A320|dingoo|app||dingooemu
"""


def info(core):
    path = os.path.join(sys.argv[1], core + "_libretro.info")
    if not os.path.isfile(path):
        return None
    text = open(path, encoding="utf-8", errors="replace").read()
    m = re.search(r'^display_name\s*=\s*"(.*)"', text, re.M)
    return m.group(1) if m else core


def q(s):
    return '"' + s.replace("\\", "\\\\").replace('"', '\\"').replace("$", "\\$") + '"'


presets, cores, missing = [], [], []
for line in TABLE.strip().splitlines():
    db, name, hints, exts, alone, ids = line.split("|")
    ids = [c for c in ids.split(",") if c]
    if not ids:  # no core can run it
        continue
    options = []
    for c in ids:
        display = info(c)
        if display is None:
            missing.append(c)
        else:
            options.append(f"CoreOption({q(c)}, {q(display)})")
    hint_list = [h for h in hints.split(",") if h]
    normalized = "".join(ch for ch in db.lower() if ch.isalnum())
    # "mame" and "mame2003" folders belong to the common MAME 2003-Plus entry.
    if normalized not in hint_list and normalized not in ("mame", "mame2003"):
        hint_list.append(normalized)
    args = [q(name), q(exts), q(db), "listOf(" + ", ".join(map(q, hint_list)) + ")"]
    if alone:
        args.append("listOf(" + ", ".join(map(q, alone.split(","))) + ")")
    presets.append("        SystemPreset(" + ", ".join(args) + "),")
    cores.append(f"        {q(db)} to listOf({', '.join(options)}),")

out = [
    "package com.retrohub.tv.data",
    "",
    "/**",
    " * The rest of the systems RetroArch has cores for, beyond the ones written out in [SystemPresets] and [CoreCatalog].",
    " * Names and core ids follow libretro's core info files. Cores are listed best first.",
    " */",
    "object ExtraSystems {",
    "    val presets: List<SystemPreset> = listOf(",
    *presets,
    "    )",
    "",
    "    val cores: Map<String, List<CoreOption>> = mapOf(",
    *cores,
    "    )",
    "}",
    "",
]
open(sys.argv[2], "w", encoding="utf-8", newline="\n").write("\n".join(out))
print(len(presets), "systems; unknown cores:", sorted(set(missing)))
