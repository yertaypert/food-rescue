# Photon address fixtures

Captured 2026-12-18 (Almaty time) from https://photon.komoot.io/ using the app's /api/ street and house filters, Almaty bias and bounding box, limit 5. Each query below ends with " Almaty". Pin responses use /reverse?limit=1 at the first Kazakh result's coordinates.

| File stem | ru | kk |
|---|---|---|
| photon-abay | проспект Абая 44 | Абай даңғылы 44 |
| photon-dostyk | проспект Достык 52 | Достық даңғылы 52 |
| photon-gogol | улица Гоголя 40 | Гоголь көшесі 40 |
| photon-tole | улица Толе би 59 | Төле би көшесі 59 |

Responses are saved as returned with JSON whitespace normalized. The original Russian queries deliberately capture weak results before the dictionary rewrites the street. Keep these fixtures independent of live provider ranking.

Data © [OpenStreetMap contributors](https://www.openstreetmap.org/copyright), [ODbL 1.0](https://opendatacommons.org/licenses/odbl/1-0/).
