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
8. **Production health is judged from AWS, not from the runner** (31 Dec 2026, Multideplo
   #21). After the update the deploy waits until Elastic Beanstalk reports the new version
   label, `Ready` and `Green` for three checks in a row; if not, it updates the environment
   back to the previous version and checks that one is `Green`. The runner's own HTTP
   calls to the site are not used for the verdict.
9. **Every deploy run has its own release label** (1 Jan 2027, Multideplo #46). The label
   is `release-<sha>-<run id>-<attempt>`. With the bare commit hash, a run on an unchanged
   Multideplo commit (a manual run after a change in this repository) failed at registering
   the version, because the label already existed. The manual trigger from decision 7 only
   works since this change.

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
- **Seen on the way:** Multideplo had more open pull requests that edit the same
  workflow (#19 acceptance IAM profile, #21 post-deploy smoke test and rollback; #18 and
  #20, the proxy suite in CI, were already merged). Both game-repository checkouts take
  the default branch separately, so a commit
  landing between the build and acceptance jobs could make them test different sources
  (RUHR-WSH-32).
- The scores table of a normal browser should be current once the deploy has gone through;
  a hard refresh once helps if the old worker is still active.

### 31 December 2026

- **Multideplo tidy-up.** The unused `DEPENDENCY_GITHUB_TOKEN` secret was deleted (the
  workflow had not used it since #28). Multideplo issues #8, #10, #16 and #17 were renamed to
  the naming scheme (`MULT-WSH-n`); MULT-WSH-16 (replace the token) was closed as done.
- **Overview again.** All open issues and pull requests in both repositories, by urgency
  with time estimates for the owner and Claude: 26 open issues and the open pull
  requests, among them nine Dependabot ones (#33 to #41 in Multideplo). RUHR-BUG-26 is closed.
- **Multideplo #21 reviewed and merged** (MULT-WSH-21, closing MULT-WSH-10). The
  review led to fixes on the branch: the rollback waits until the environment is `Ready`
  before its update, and refuses to run without a distinct previous version. The
  wait and rollback scripts were tried against a mocked `aws` command: normal path, the old
  version staying, a flapping state, a normal rollback, an environment that never gets
  `Ready`, and a missing or equal previous version. Merging it started the second production
  deploy of the day: build, acceptance and deploy all passed, and *Wait for Production to
  Run the New Version* succeeded, so a healthy single instance does report `Green` and the
  version label switches as assumed. The rollback step was skipped, so the real rollback
  path is still untried.
- **Multideplo #19** (acceptance environment with its own IAM profile) was checked: it merges
  cleanly with #21 and main, but has no effect until the profile is created in the AWS
  console. Not merged.

### 1 January 2027

- **PWA check (RUHR-WSH-41).** Checked against a local build: headers, manifest, icons, the
  links in the page and `sw.js`. It met the install rules, with gaps: the worker did not
  pre-cache the CSS and JS, its offline fallback `/index.html` is not a route of this app,
  the manifest shortcut `/?new=1` was not acted on, and both icons claimed `any maskable` in
  one entry. Filed as RUHR-WSH-47 and fixed in #48: the shell is pre-cached, the fallback is
  the cached `/`, `/?new=1` shows the new-game screen, the icons are split and two padded
  maskable icons were added, and the cache name is `ruhrohgue-v8`. Tested locally: 178 unit
  tests, 5 browser scenarios, and a headless Chromium run that started `/` and `/?new=1`
  with the network off (the game script ran from the cache). RUHR-WSH-41 was closed with a
  note: installability and offline start on the live site, through Cloudflare, are not
  checked.
- **A manual deploy run failed, production untouched.** The run on Multideplo's unchanged
  `main` passed build and acceptance but stopped at registering the production version:
  `release-<sha>` already existed from the push-triggered run an hour earlier, which had
  built before #48 was merged. Side effect: its upload had overwritten the bundle file of
  that existing version in S3 (the running instance is not affected). The run log also
  showed the storage bucket name, which contains the AWS account number, in a public
  repository. The old logs still contain it.
- **Multideplo #46 fixed both** (decision 9; the bucket name is masked with `add-mask`). Its
  push needed the GitHub CLI's active account switched from `Tjolo2` (403 on push) back to
  `roncproject`. Merging it started a production deploy: build, acceptance and deploy green,
  *Wait for Production to Run the New Version* passed, rollback skipped, no readable bucket
  name in the log. It carries #48, so the PWA fix is deployed; not yet checked on the live
  site.
- **Seen in Multideplo:** its own sessions merged a grouped Dependabot configuration (#41),
  closed the nine separate update pull requests, and opened two grouped ones (#42, #43);
  MULT-WSH-17 (app2) was closed and #26 merged. Not reviewed by me.

### 2 January 2027

- **Cloudflare steps** for RUHR-BUG-14 (find what blocks `/manifest.json`) and RUHR-WSH-43
  (bypass the edge cache for `/sw.js`, purge, check `cf-cache-status`) were written out for
  the owner. Not done yet.
- **RUHR-WSH-43, app side** (#49, open, not merged): `/sw.js` is served with
  `Cache-Control: no-cache` by a new `StaticResourceConfig`; other static files are
  unchanged and an unchanged worker still answers `304`. Tested locally: 180 unit tests,
  5 browser scenarios, the real jar (header present, `304` on revalidation). The issue stays
  open until the Cloudflare side is checked.
- **Omegon Cloud.** The owner was invited to Omegon Cloud, a young Swedish (Stockholm)
  container host, invite-only and free for now. From its landing page and the founder's post
  (15 Nov 2026, "not ready for production apps yet"): a Docker image is pushed to its own
  registry and gets an HTTPS URL, Spring Boot is listed; persistent volumes, ports, memory
  limits, logs, Cloudflare and the terms are not stated, and the landing page and the post
  disagree on whether managed storage exists. A test plan (the same image, a separate
  URL, ten checks, a decision table, no production change) is in the owner's
  `doc/omegon-test-plan.md`, outside this repository. Not started: Phase 1 is a local image
  build. The game's S3 client has no endpoint setting, so their storage would need a code
  change.

## Open

- **For the owner:**
  1. Check `/dev/scores` in a normal window after a hard refresh (the deploy has gone
     through); and that the site plays normally on the t3.small.
  2. Later, delete the unused AWS access-key secrets in Multideplo and the IAM key (last
     step of the acceptance-gate plan, MULT-WSH-8).
  3. Decide the open questions: RUHR-WSH-23 (should escaping the dungeon score?),
     RUHR-WSH-24 (the open CORS setting), RUHR-WSH-40 (search engines and the geo-block).
  4. Cloudflare: find what blocks `/manifest.json` (RUHR-BUG-14) and add a cache bypass for
     `/sw.js` (RUHR-WSH-43); then check the live site from NL, BE or LU: installable,
     offline start, `cf-cache-status` not `HIT` for `/sw.js`.
  5. Decide whether to start the Omegon Cloud test (Phase 1, the local image build).
- **Waiting for a decision:** #49 (`Cache-Control` for `sw.js`) is open; after merging it,
  Multideplo has to be run for it to go live.
- **Next to build:** RUHR-WSH-15 (privacy notice and imprint, the owner supplies the legal facts),
  RUHR-WSH-39 (country check in the app).
- **Later:** RUHR-BUG-17 (starvation never happens), RUHR-BUG-25 (AGENTS.md out of date),
  RUHR-WSH-27 (own rank on the death screen), RUHR-WSH-30 (Dutch comments), RUHR-WSH-32
  (versioning and release tags), RUHR-WSH-35 (15-line technical description).
- **Parked:** RUHR-WSH-37 (move off AWS), RUHR-WSH-10 (deploy webhooks, may be obsolete),
  RUHR-WSH-11 and RUHR-WSH-22 (more browser tests), RUHR-BUG-42 (Playwright version).
- **Multideplo:** MULT-WSH-8 (PR #19, needs the AWS console), the grouped Dependabot pull
  requests #42 and #43, MULT-WSH-3 (concept e2e test). Old run logs still show the storage
  bucket name; they can be deleted in the Actions tab.
- Watch the t3.small: restarts, memory, and the EC2 line in Cost Explorer.
