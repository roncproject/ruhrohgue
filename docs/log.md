# Development log

How RuhRohgue is run, the decisions that shaped it, and what was done, day by day. A new
entry is added after each working session, at the bottom of *Sessions*.

Entries start on 30 December 2026. Earlier history is in the Git log and the closed
issues and pull requests of this repository and of Multideplo.

## Start

RuhRohgue is a vibe-coded Java port of the roguelike Hack 1.0.2 (CWI Amsterdam, 1985):
a Spring Boot 3.2.5 / Java 17 application with a vanilla-JavaScript PWA front end. It is
a personal project, in development, with no guarantees.

It runs in production on AWS Elastic Beanstalk (Docker, single instance, Paris), behind
Cloudflare at ruhrohgue.dev, with the high scores in S3. The container image, its nginx
and the deploy pipeline live in a separate repository, **Multideplo**; this repository
holds the game, its tests and its documentation only.

## Naming

Issues and pull requests are named `<REPO>-<TYPE>-<number>`, where the repository code is
`RUHR` (ruhrohgue), `MULT` (multideplo) or `SEFK` (sefkhet-abwy), the type is `BUG` or
`WSH` (wish), and the number is GitHub's own issue or pull request number. In a title:
`RUHR-BUG-26 /dev/scores is served stale by the service worker`. Older names (`TRK-013`,
`WISH-11`) remain in commit messages and old comments.

## Design decisions

Each decision has the date it was made and the reason. A later decision that changes an
earlier one says so.

1. **Names carry the repository, the type and GitHub's number** (17 Nov 2026, #36). Hand
   numbering collided across repositories (WISH-05 existed in two of them). GitHub's number
   is unique and needs no counter.
2. **Multideplo owns packaging and deploying; this repository has no Dockerfile**
   (#29). Merging here does not deploy: a push to Multideplo's `main`, or a manual run of
   its workflow, builds the latest `main` of this repository and ships it.
3. **The production instance is a t3.small** (23 Nov 2026). The game needs well under 2 GB,
   and no third application is planned, so the t3.medium was halved. Watch for
   `OutOfMemoryError` and restarts; t3.micro is too tight.
4. **The move to Hetzner Cloud waits** (23 Nov 2026, #37). The saving after the shrink is
   about 10 dollars a month and would take over patching and backups. The plan is in the
   owner's `doc/migration-plan.md`.
5. **The live demo is limited to the Netherlands, Belgium and Luxembourg** (1 Dec 2026,
   #38), blocked at Cloudflare. The app itself checks no country yet (#39). The block also
   keeps search engines out (#40).
6. **Multideplo checks out this public repository without a token** (31 Dec 2026,
   Multideplo #28). Its stored token had expired and nothing needs one.
7. **The deploy workflow can be started by hand** (31 Dec 2026, Multideplo #22), from the
   Actions tab on `main`. A manual run is a real production deploy.

## Sessions

### 30 December 2026

- **Overview.** All open issues listed by urgency, with a rough time estimate for the owner
  and for Claude. The last commit before today was on 1 December.
- **RUHR-BUG-26 fixed** (#44): `sw.js` now serves `/dev/scores` network-first, like the
  game API, and the cache name is `ruhrohgue-v7`, so installed workers refresh. A test
  (`ServiceWorkerRoutingTest`) fails if `/dev/scores` or the game routes leave the
  network-first list. Tested locally: 175 unit tests, 5 browser scenarios, 50 Postman
  iterations (150 assertions), no failures. Not tried in a real browser or on production.
- **Found while testing, filed:** RUHR-BUG-42 (Playwright 1.42 downloads its browsers from a
  host that now answers HTTP 400; the tests passed only because a browser was already
  installed) and RUHR-WSH-43 (`sw.js` is served without `Cache-Control`, and Cloudflare
  caches `.js` files by default, so a changed worker may reach players late). Neither is
  checked on production.
- **Getting the fix live.** The last deploy was 14 November, and merging here does not
  deploy, so Multideplo had to be run. It took three tries; production was not touched by
  any of them, because each stopped in the build job:
  - Multideplo #22 added a manual trigger (`workflow_dispatch`). The merge itself was a push
    to `main` and started a run. It failed at the checkout of this repository: *Bad
    credentials*, the stored token had expired.
  - Multideplo #28 removed the token from both checkouts of this public repository. The next
    run got past the checkout and failed in the nginx proxy suite (new since the last
    deploy): the runner's default Python is 3.14, which has no prebuilt `greenlet` 3.0.3
    that `playwright 1.47.0` pins, so pip tried to compile it.
  - Multideplo #30 runs that suite on Python 3.12. The run after that merge got through the
    setup and ran the suite for the first time: 3 of 4 scenarios passed, and *Explicit
    /app1/ alias serves the same game* failed with `expected 200, got 404`. Cause: in
    `nginx.conf`, `location /app1/` has `proxy_pass http://127.0.0.1:8081;` without a path,
    so nginx forwards `/app1/` unchanged and the game has no such route. The alias has
    probably never worked; it is not what visitors use (they use `/`). A real finding, not a
    flaky test. Production was again not touched.
  - Multideplo #32 added the trailing slash to that `proxy_pass`. Checked first in a local
    container built from the real image: `/app1/` went from 404 to 200, the other routes
    unchanged. The run after that merge (31 Dec, 00:14 UTC) passed all three jobs: build
    (with the proxy suite), the temporary acceptance environment with the browser and API
    tests, and the production deploy. The first successful deploy since 14 November, carrying
    the RUHR-BUG-26 fix. Not yet confirmed in a browser.
- **Seen on the way:** Multideplo has three more open pull requests that edit the same
  workflow (#19 acceptance IAM profile, #20 proxy suite in CI, #21 post-deploy smoke test and
  rollback). Both game-repository checkouts take the default branch separately, so a commit
  landing between the build and acceptance jobs could make them test different sources
  (RUHR-WSH-32).
- The scores table of a normal browser should be current once the deploy has gone through;
  a hard refresh once helps if the old worker is still active.

## Open

- **For the owner:**
  1. Check `/dev/scores` in a normal window after a hard refresh (the deploy has gone
     through); and that the site plays normally on the t3.small.
  2. Delete the old `DEPENDENCY_GITHUB_TOKEN` secret in Multideplo (nothing uses it), and
     later the AWS access-key secrets.
  3. Decide the open questions: RUHR-WSH-23 (should escaping the dungeon score?),
     RUHR-WSH-24 (the open CORS setting), RUHR-WSH-40 (search engines and the geo-block).
  4. Cloudflare: check the country rule and a cache rule for `/sw.js` (RUHR-WSH-43).
- **Next to build:** RUHR-WSH-41 (check the PWA still works), RUHR-BUG-14 (Cloudflare
  manifest), RUHR-WSH-15 (privacy notice and imprint, the owner supplies the legal facts),
  RUHR-WSH-39 (country check in the app).
- **Later:** RUHR-BUG-17 (starvation never happens), RUHR-BUG-25 (AGENTS.md out of date),
  RUHR-WSH-27 (own rank on the death screen), RUHR-WSH-30 (Dutch comments), RUHR-WSH-32
  (versioning and release tags), RUHR-WSH-35 (15-line technical description).
- **Parked:** RUHR-WSH-37 (move off AWS), RUHR-WSH-10 (deploy webhooks, may be obsolete),
  RUHR-WSH-11 and RUHR-WSH-22 (more browser tests), RUHR-BUG-42 (Playwright version).
- Watch the t3.small: restarts, memory, and the EC2 line in Cost Explorer.
