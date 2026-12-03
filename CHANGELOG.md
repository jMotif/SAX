# Changelog

All notable changes to jmotif-sax are documented here.
This project adheres to [Semantic Versioning](https://semver.org/).

## [Unreleased]

## [2.0.3] — 2026-12-03

### Fixed
- **Discords:** HOT-SAX and brute-force search now consider the last window (start
  `n - w`); it was skipped as a candidate and as a nearest neighbour, so a discord at
  the series tail, or one whose true neighbour is the tail window, came out wrong.
  Brute-force self-match exclusion is now `|i - j| < w` (was `<= w`), the same as
  HOT-SAX, jmotif-R and saxpy. Results now match saxpy's exact brute force on 300
  random-walk cases (was 8 HOT-SAX and 17 brute-force mismatches).

### Changed
- **HOT-SAX performance:** distances no longer copy and z-normalize each candidate
  window per call: per-window mean and SD are precomputed once, using the same
  arithmetic as `TSProcessor`, and the sum uses primitives. Early abandoning
  stops at the running nearest-neighbour distance. Discords, NN distances and
  distance-call counts are bit-identical to the previous code; search is ~3x faster.

## [2.0.2] — 2026-07-22

Maintenance and quality release on top of **2.0.1**. No public API changes.

### Changed
- **Build:** added a **PMD + SpotBugs** static-analysis quality gate (`-Pquality`); fixed
  resource leaks surfaced by the gate.
- **Dependencies:** `logback-classic` is now **test** scope only (runtime logging is the
  caller's responsibility).
- **Logging:** removed dead commented-out debug prints in `SAXProcessor`, `SAXWorker`, and
  `HOTSAXImplementation`.

### Fixed
- **`approximationDistance` z-norm threshold** is now consistent with `znorm()` (same
  `n_threshold` semantics).

### Performance
- **`TSProcessor` mean/var/stDev:** avoid `Integer` boxing in hot paths (#24).

### Docs
- README cross-links to GrammarViz 3.0 and the jMotif stack; badge URLs updated.

## [2.0.1] — 2026-07-09

Stack alignment release: depends on the 2.0.0 cross-implementation convention set
(population z-norm, fractional PAA, on-breakpoint symbol above the cut, z-normed discord
distance, lowest-index tie-break). Published to Maven Central.

## [2.0.0] — 2026-06-30

First release of the aligned 2.x line. See git tag `jmotif-sax-2.0.0` and the
[jmotif-conformance](https://github.com/jMotif/jmotif-conformance) golden tests for
behavioral details shared with saxpy and jmotif-R.
