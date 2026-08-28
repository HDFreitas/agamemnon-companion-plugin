# Plugin Hub submission (manual step)

The plugin source lives in this repository. To publish on the RuneLite Plugin Hub,
open a pull request on [runelite/plugin-hub](https://github.com/runelite/plugin-hub)
with a new file `plugins/agamemnon-companion` containing:

```
repository=https://github.com/HDFreitas/agamemnon-companion-plugin.git
commit=<40-character hash from git log -1 --format=%H>
warning=This plugin submits your IP address to a 3rd-party server not controlled or verified by RuneLite developers.
```

Replace `commit=` with the exact commit you want users to receive. Updates are
the same flow: push a new commit here, then open a plugin-hub PR that bumps
`commit=`.

See also `plugin-hub-submission/agamemnon-companion.properties` for a copy-paste
template.

## Before submitting

- [ ] `./gradlew test` passes
- [ ] README lists every data category sent
- [ ] `runelite-plugin.properties` has `build=standard`
- [ ] CI on the plugin-hub PR is green
- [ ] Wait for human review (HTTP plugins are checked against Jagex rules)

The API and dashboard remain in the [agamemnon-companion](https://github.com/HDFreitas/agamemnon-companion) monorepo.
