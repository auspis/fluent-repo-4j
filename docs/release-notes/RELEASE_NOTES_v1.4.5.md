# Release Notes - v1.4.5

Release date: 2026-12-27

## Highlights

This patch release fixes Spring Boot 3.5.16 compatibility in `PartTreeAdapter` and prevents Spotless from corrupting Markdown frontmatter.

## Included Commits

- `5142ae8` - fix: spring boot 3.5.16 PartTreeAdapter compatibility (#60)
  * resolve the first property segment compatibly across Spring Data versions
  * update the CI matrix to test Spring Boot 3.5.16
- `a53d995` - Fix spotless frontmatter corruption (#61)
  * correct YAML frontmatter in agent and skill Markdown files
  * exclude `.github/**/*.md` from Spotless Markdown formatting
- `4268592` - fix: correct YAML formatting in SKILL.md metadata section

## Full Changelog

- https://github.com/auspis/fluent-repo-4j/compare/v1.4.4...v1.4.5

