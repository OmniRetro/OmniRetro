#!/usr/bin/env python3
"""Turns Redump or No-Intro clrmamepro .dat files into the serial TSV the app reads, in file order. Format: see README.md."""
import re
import sys

GAME_NAME = re.compile(r'^\s*name "(.*)"\s*$')
GAME_SERIAL = re.compile(r'^\s*serial "(.*)"\s*$')
DISC_SERIAL = re.compile(r"^([A-Z]{4}-[0-9]{5})(.*)$")
DASHES = re.compile(r"-+")
GAME_CODE = re.compile(r"^DL-DOL-([0-9A-Z]{4})-")
DISC_SUFFIX = re.compile(r"-[0-9]$")
DISC_MARK = re.compile(r" \(Disc [0-9]+\)")
PRODUCT_CODE = re.compile(r"^[CK]TR-[PN]-[0-9A-Z]{4}$")
# The code the SDK gives a homebrew that sets none, which a game of the dat (a prototype) also carries.
PLACEHOLDER_CODE = "CTR-P-CTAP"


def parse(lines):
    """The names of the games of each serial, in file order, and the names of the games without one."""
    names = {}
    without = set()
    in_game = False
    name = None
    for line in lines:
        if line.startswith("game ("):
            in_game = True
            name = None
            continue
        if not in_game:
            continue
        if name is None:
            name_match = GAME_NAME.match(line)
            if name_match is not None:
                name = name_match.group(1)
                without.add(name)
            continue
        serial_match = GAME_SERIAL.match(line)
        if serial_match is not None:
            without.discard(name)
            for serial in serial_match.group(1).split(","):
                names.setdefault(serial.strip(), []).append(name)
    return names, without


def region_known(names, without):
    """Without the serials whose game also exists in another region with no serial listed: the disc could be that one."""
    kept = {}
    for serial, games in names.items():
        others = [name for name in without if name.partition(" (")[0] == games[0].partition(" (")[0]]
        if all(regions(name) & regions(games[0]) for name in others):
            kept[serial] = games
    return kept


def disc_serials(names):
    """
    Only the serials a disc carries (AAAA-ddddd): AAAA-ddddd<anything> counts as its base when the base is not listed itself.
    The PlayStation 2 dat writes some with several dashes (SLES---54355).
    """
    single = {}
    for serial, games in names.items():
        single.setdefault(DASHES.sub("-", serial), []).extend(games)
    names = single
    kept = {}
    for serial, games in names.items():
        match = DISC_SERIAL.match(serial)
        if match is None:
            continue
        base = match.group(1)
        if serial == base or base not in names:
            kept.setdefault(base, []).extend(games)
    return kept


def game_codes(names):
    """
    Only the GameCube serials (DL-DOL-GALE-USA), by the 4-character game code the disc header starts with; its last letter tells
    the region. A Korean disc has the code of the USA one and cannot be told from it: when a code has both, the Korean game is left out.
    """
    by_code = {}
    for serial, games in names.items():
        match = GAME_CODE.match(serial)
        if match is not None:
            by_code.setdefault(match.group(1), {})[serial] = games
    kept = {}
    for code, serials in by_code.items():
        others = [serial for serial in serials if "-KOR" not in serial]
        for serial in others or serials:
            kept.setdefault(code, []).extend(serials[serial])
    return kept


def product_numbers(names):
    """
    The Dreamcast serials as the app reads them on a disc, letters and digits only (MK5105950 for MK-51059-50). The dat drops the MK of
    the American discs of Sega (51059) and writes the serial of a set again with the number of each disc (MK-51059-50-0): that one is not on the disc.
    """
    kept = {}
    for serial, games in names.items():
        for name in games:
            product = serial
            if DISC_MARK.search(name) is not None:
                product = DISC_SUFFIX.sub("", serial)
            product = re.sub("[^A-Z0-9]", "", product.upper())
            if re.fullmatch("[0-9]{5}", product):
                product = "MK" + product
            if product and name not in kept.setdefault(product, []):
                kept[product].append(name)
    return {product: games for product, games in kept.items() if games}


def product_codes(dat_paths):
    """
    The Nintendo 3DS product codes of games (CTR-P-BP4J for a cartridge, CTR-N- for an eShop game, KTR-P- for a New 3DS only one) of
    several dat files, as (names, without) of the first dat that has the code: the cartridge dat comes first and its title wins. A code the
    dat writes otherwise (an update CTR-U-, a DLC CTR-M-, a demo CTR-T-) is left out, as is the placeholder.
    """
    names = {}
    without = set()
    for path in dat_paths:
        dat_names, dat_without = parse_file(path)
        for code, games in dat_names.items():
            if PRODUCT_CODE.match(code) and code != PLACEHOLDER_CODE and code not in names:
                names[code] = games
        without |= dat_without
    return names, without


def regions(name):
    """The regions of a name: the words of its first tag, "(USA, Europe)"."""
    tag = name.partition(" (")[2].partition(")")[0]
    return set(tag.split(", "))


def title_of(games):
    """The title of a serial that [games] share: None when it does not tell which game, or which region, the disc is."""
    if len({name.partition(" (")[0] for name in games}) > 1:
        return None
    if not set.intersection(*(regions(name) for name in games)):
        return None
    title = next((name for name in games if "(Rev" not in name), games[0])
    if len({tuple(DISC_MARK.findall(name)) for name in games}) > 1:
        return DISC_MARK.sub("", title)
    return title


def check(titles):
    for serial, title in titles.items():
        if serial == "" or " " in serial or "\t" in serial:
            sys.exit(f"invalid serial: {serial!r}")
        if "\t" in title:
            sys.exit(f"tab in the title of {serial}: {title!r}")


def parse_file(path):
    with open(path, encoding="utf-8") as dat:
        return parse(dat)


USAGE = (
    "usage: generate_serials.py [--disc-serials | --game-codes | --product-numbers] <input.dat> <output.tsv> <source repo@commit> <licence>\n"
    "       generate_serials.py --product-codes <input.dat>... <output.tsv> <source repo@commit> <licence>"
)


def main(argv):
    options = [arg for arg in argv[1:] if arg.startswith("--")]
    args = [arg for arg in argv[1:] if not arg.startswith("--")]
    if options not in ([], ["--disc-serials"], ["--game-codes"], ["--product-numbers"], ["--product-codes"]):
        sys.exit(USAGE)
    product_code_list = options == ["--product-codes"]
    dat_count = len(args) - 3
    if dat_count < 1 or (dat_count > 1 and not product_code_list):
        sys.exit(USAGE)
    dat_paths, (tsv_path, source, licence) = args[:dat_count], args[dat_count:]
    if product_code_list:
        names, without = product_codes(dat_paths)
    else:
        names, without = parse_file(dat_paths[0])
    if options == ["--disc-serials"]:
        # These serials differ from one region to the next.
        names = disc_serials(names)
    elif options == ["--game-codes"]:
        names = region_known(game_codes(names), without)
    elif options == ["--product-numbers"]:
        names = region_known(product_numbers(names), without)
    else:
        names = region_known(names, without)
    titles = {}
    for serial, games in names.items():
        title = title_of(games)
        if title is not None:
            titles[serial] = title
    check(titles)
    with open(tsv_path, "w", encoding="utf-8", newline="\n") as tsv:
        tsv.write(f"# source: {source}; licence: {licence}\n")
        for serial, title in titles.items():
            tsv.write(f"{serial}\t{title}\n")


main(sys.argv)
