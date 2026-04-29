# Publishing Checklist

Use this before uploading VolleyCore to Modrinth, SpigotMC, GitHub, Discord, or any public download page.

## Ownership

- Confirm `AUTHORS.md`, `NOTICE`, `README.md`, `pom.xml`, and `plugin.yml` name RIMUMURU as the author/maintainer.
- Keep release artifacts named `VolleyCore` and use the namespace `dev.rimumuru.volleycore`.
- Do not upload old jars, old resource packs, or files with legacy plugin names.
- Keep dated build artifacts or git tags for release proof.

## License

- The current repository license is GPL-3.0 via `LICENSE`.
- If you distribute a jar under GPL-3.0, publish or offer the corresponding source code for that exact release.
- If you want a proprietary or paid closed-source release later, pause and choose that license deliberately before publishing.
- Do not remove third-party notices from dependencies or bundled assets.

## Release Package

- Build a fresh jar from the current source.
- Include `LICENSE`, `NOTICE`, and `AUTHORS.md` with source releases.
- Include `FULL_GUIDE_RU.md` or a link to the guide.
- Include the matching `VolleyCoreBallPack.zip` if the release requires the resource pack.

## Final Checks

- Search the jar/source for legacy package names and old plugin names.
- Verify `/vc guide`, `/vc arena list`, `/vc team info`, and the resource pack on a clean test server.
- Check that `plugin.yml` has no legacy aliases or legacy permission nodes.
- Keep screenshots/video of the release working on the target Paper version.
