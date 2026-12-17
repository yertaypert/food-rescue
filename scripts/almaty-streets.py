"""Build the FoodRescue street index from a Geofabrik Kazakhstan PBF (OSM, ODbL 1.0)."""
import argparse
import json
from collections import defaultdict
from pathlib import Path

import osmium
from shapely.geometry import LineString
from shapely.ops import polygonize, unary_union
from shapely.prepared import prep

ROOT = Path(__file__).resolve().parents[1]
ROADS = "primary secondary tertiary residential living_street unclassified trunk pedestrian".split()


def key(value):
    return ' '.join(value.lower().split())


def extract(pbf):
    relations = osmium.FileProcessor(pbf, osmium.osm.RELATION)
    candidates = (r for r in relations if r.tags.get('boundary') == 'administrative'
                and r.tags.get('admin_level') == '4'
                and (r.tags.get('ISO3166-2') in ('KZ-75', 'KZ-ALA') or r.tags.get('name:en') == 'Almaty'))
    city = next(candidates)
    print('Almaty relation', city.id, city.tags.get('ISO3166-2'), flush=True)
    members = {m.ref: m.role for m in city.members if m.type == 'w' and m.role in ('outer', 'inner')}
    boundaries = defaultdict(list)
    streets = []
    ways = (osmium.FileProcessor(pbf, osmium.osm.NODE | osmium.osm.WAY)
            .with_locations('sparse_mem_array').with_filter(osmium.filter.EntityFilter(osmium.osm.WAY)))
    for way in ways:
        if way.id in members:
            boundaries[members[way.id]].append(LineString([(n.lon, n.lat) for n in way.nodes]))
        if way.tags.get('highway') not in ROADS or not way.tags.get('name'):
            continue
        node = way.nodes[0]
        if node.location.valid() and 76.5 < node.lon < 77.4 and 42.8 < node.lat < 43.6:
            streets.append((LineString([(n.lon, n.lat) for n in way.nodes]), dict(way.tags)))
    outer = unary_union(list(polygonize(boundaries['outer'])))
    if outer.is_empty or len(members) != sum(map(len, boundaries.values())):
        raise ValueError('Missing Almaty boundary ways')
    polygon = prep(outer.difference(unary_union(list(polygonize(boundaries['inner'])))))
    return [tags for line, tags in streets if polygon.intersects(line)]


def generate(rows, variants):
    groups = defaultdict(list)
    for row in rows:
        groups[key(row['name'])].append(row)
    if not groups:
        raise ValueError('No city streets found')
    print('Distinct local names:', len(groups))
    for fields in [('name:ru',), ('name:kk',), ('name:ru', 'name:kk')]:
        print(fields, sum(any(all(row.get(k) for k in fields) for row in group) for group in groups.values()))

    entries = []
    ambiguous = 0
    for name, group in sorted(groups.items()):
        def values(tag):
            return sorted({x[tag].strip() for x in group if x.get(tag)}, key=lambda s: (key(s), s))

        local = values('name')[0]
        if not any(c.isalpha() for c in local):
            continue
        ru, kk, en = map(values, ('name:ru', 'name:kk', 'name:en'))
        if any(len(set(map(key, names))) > 1 for names in (ru, kk, en)):
            ambiguous += 1
            continue
        aliases = variants.get(name, [])
        names = sorted(set(ru + kk + en + aliases) - {local})
        if names:
            entries.append(dict(local=local, russian=ru[0] if ru else None, aliases=names))
    print('Conflicting groups skipped:', ambiguous, 'Indexed:', len(entries))
    missing = variants.keys() - {key(e['local']) for e in entries}
    if missing:
        raise ValueError(f'Review conflicting or missing local names: {missing}')
    return entries


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('pbf')
    parser.add_argument('--cache', type=Path, help='Local intermediate JSON for reviewing the same extract')
    parser.add_argument('--report', action='store_true')
    args = parser.parse_args()
    if args.cache and args.cache.exists():
        rows = json.loads(args.cache.read_text())
    else:
        rows = extract(args.pbf)
        if args.cache:
            args.cache.write_text(json.dumps(rows, ensure_ascii=False))
    variants = {} if args.report else json.loads((ROOT / 'scripts/almaty-variants.json').read_text())
    entries = generate(rows, variants)
    if not args.report:
        dest = ROOT / 'app/src/main/resources/almaty-streets.json'
        dest.write_text('[\n' + ',\n'.join(json.dumps(e, ensure_ascii=False) for e in entries) + '\n]\n')


if __name__ == '__main__':
    main()
