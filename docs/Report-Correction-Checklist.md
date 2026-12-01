# Report Correction Checklist

The report (`*-report.docx` / PDF) is submitted separately and is git-ignored. Fix each item in the local file, then tick it off.
Only state facts you can verify from the repository, the commit history or your own recorded test output.

## Identity and metadata

- [ ] **Team members and majors:** list every member's real name and the correct **undergraduate major** as registered. Remove placeholder rows ("Member 1-4"). Do not copy majors from another document without checking.
- [ ] **Repository URL:** use exactly `https://github.com/fql9/DS5003-ShopSphere` everywhere (cover page, references, appendix). Add the submission commit hash and tag.
- [ ] **Course/track wording:** "DS5003, Track 1 - Database Application Development".
- [ ] **Contributions:** describe only verified contributions. The git history to date is led by one author (Peter FU); each member must fill in their own verified role (commits, reviews, report sections, testing, video) instead of an assumed equal split.

## Figures and evidence

- [ ] **ER image:** replace the existing ER image with one exported from `docs/ER-Diagram.md` (Mermaid) so it matches V1 (six tables, `checkout_key`, order pricing fields, ledger `order_id`/`actor_user_id`, `phone`).
- [ ] **Remove the AI watermark/logo** from any figure or generated image; regenerate or crop from the source.
- [ ] Add the architecture diagram from `docs/Architecture.md`.
- [ ] Use real query output (copy from `sqlite3` or the scripts), not retyped values. Include the SQLite version.
- [ ] Normalization section must match `docs/Normalization.md` (including the documented denormalised columns).

## Claims to remove or prove

- [ ] **Unsupported benchmarks:** delete any speed-up percentages, latency numbers, "handles N users", or scalability claims that were not produced by `scripts/run-query-plan-experiments.py` on your own machine. If kept, quote the script output, environment table and limitations from `docs/Query-Plan-Results.md`.
- [ ] **Payment:** state card/UPI is a simulation; delete "secure payment", "PCI", "encrypted card" style wording.
- [ ] **E-mail:** do not claim customers receive e-mail unless SMTP was configured and tested.
- [ ] **Deployment/hosting:** remove production-hosting, MySQL/Aiven or cloud-scale claims unless actually configured and tested.
- [ ] **Security:** claim only what exists and is tested (BCrypt, session cookie, CSRF, role checks, blocked-account check) - see `SecurityIntegrationTest`.
- [ ] **Tests:** report test counts only from a completed `./mvnw verify` / smoke test / `npm test` run; include date and commit hash.

## Video and format

- [ ] **Duration:** final video 6:30 - 7:00 (target 6:40); state the actual duration. Re-record using `docs/Video-Script-6m40.md`.
- [ ] Working video link (test while logged out / on another device).
- [ ] **PDF naming:** export the PDF with the exact file name required by the course submission instructions (confirm the pattern with the instructor/announcement; keep it consistent between the portal and the file). Do not leave "final_v2"-style names.
- [ ] PDF renders correctly on another device: fonts, figures, page numbers, table of contents, hyperlinks.
- [ ] No personal paths, credentials, tokens or card-like numbers in screenshots.

## Repository hygiene before submission

- [ ] `git ls-files` shows no `.docx`, `.pdf` report, `.mp4`, `*.db`, `.env`.
- [ ] README states the commands that were actually run for the submission commit.
- [ ] Tag the exact submission commit and cite the tag in the report.
