# Seeding a test server's Discover sliders

The discovery hubs show the rows a server's Discover settings list. The demo has a few. A real server has whatever its admin set up. To try every kind of row on a test server, run `tools/seed-discover-sliders.py` against it.

Run it by hand. It is not part of the build and CI never runs it.

## Run it

```
SEERR_URL=http://192.168.1.20:5055 SEERR_API_KEY=<an administrator's key> tools/seed-discover-sliders.py
```

It needs Python 3 and nothing else. Both variables are required, and the key must be an administrator's.

| Flag or variable | What it does |
| --- | --- |
| `--dry-run` | Reads from the server, prints each write it would make, and writes nothing. |
| `--clean` | Removes the sliders the script made. It leaves everything else alone, including the built-in sliders it switched on. |
| `SEED_REGION` | The region for the streaming sliders. The default is `GB`. |

## What it sets

It adds one custom slider of each kind the hubs map. Each is titled `Seed: ...`, so running the script again updates them and does not add copies. The server saves a new slider switched off, so the script then switches on every built-in slider and every seeded one, in one write that keeps the server's order and leaves other sliders as they were.

| Kind | Holds | Shows on |
| --- | --- | --- |
| Movie keyword | the keyword `superhero` | Movies |
| TV keyword | the keyword `anime` | Series |
| Movie genre | Science Fiction | Movies |
| TV genre | Sci-Fi & Fantasy | Series |
| Studio | Pixar | Movies |
| Network | Netflix (TMDB id 213) | Series |
| Search | the text `heist` | Movies and Series |
| Movie streaming | Netflix, Amazon Prime Video and Disney Plus, where the region lists them | Movies |
| TV streaming | the same providers | Series |

The built-in sliders (recently added, recent requests, watchlist, trending, popular and upcoming, genres, studios and networks) need no data.

The ids come from the server itself. The script searches by name through the server's own lookups, so each slider holds an id TMDB really has. The network is the one exception, because TMDB has no network search. The script asks the server for that id's name and prints it.

## What it never does

- It never deletes a slider it did not make.
- It never resets the list.
- It never touches users, requests, or any setting outside Discover.
- It never writes a slider with empty data. If a lookup finds nothing, it names that slider as skipped and goes on.

The server's other custom sliders are kept in place, because every write sends the whole list back with each slider as it was.

## What it prints

It prints how many sliders it added, updated and skipped. It then lists every slider on the server: its id, kind, whether it is on, its title, which hub it shows on, and the data it holds with the name that data resolved to. A dry run prints the writes and not the list.

## The Emby test pair

Emby is checked against a throwaway pair on the test host: Emby 4.10.2.0, and Seerr 3.5.2 set up on that Emby. They are for checking by hand. CI never reaches them.

The library holds the same three synthetic films as the Jellyfin test server. Each is a short generated clip with a made-up title, so no real content is on it.

| User | Role |
| --- | --- |
| `claude-admin` | The owner, and the Seerr administrator. |
| `claude` | A plain user with the REQUEST permission only. |

### How it was made

1. Start Emby with an empty data folder.
2. Finish its first-run setup through its `/Startup/*` API: the server's language, the first user, then the end of the wizard. No browser is needed.
3. Add the three films to a Movies library and let Emby scan it.
4. Start Seerr and sign in with `POST /auth/jellyfin` and `serverType` 3, which is Emby. The first sign-in creates the owner and finishes Seerr's own setup. Seerr uses its Jellyfin routes for Emby.
5. Create the second user in Emby, then import it from Seerr's user import.

### What was checked on a phone

The checks used a build of `main` on a Pixel.

- Sign-in with an Emby username and password. Quick Connect is hidden, because the server does not offer it.
- The labels. The settings hub, the media-server page, the users list and the import row all read "Emby" and never "Jellyfin".
- The media-server settings page: the library toggle, the library re-read, a full scan (the server processed all eleven files), and the host, port, SSL, API key, URL base and external host fields. The page shows no confirmation after the re-read or the scan.
- The user import. The picker says everyone is already imported.
- Watch. Seerr's Emby link is `…/web/index.html#!/item?id=15&…`, and `itemIdOf` reads `15`. Watch opens the Emby web page in a custom tab. No Emby phone app was installed, so `serviceApps()` is unchanged.

### Not checked yet

- The hand-off to the Emby TV app, which needs that app on a device.

### The demo

The demo shows a Jellyfin server and has no Emby variant. Emby runs the same code, and what differs was checked on this pair, so a reviewer gains nothing from a second hand-written server model.
