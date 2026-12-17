# Stellar star catalog / Stellar 恒星星表

The bundled `stars_0_0v0_21.cat` contains 5,046 records from Stellarium's `stars/hip_gaia3` catalog. It combines Hipparcos astrometry from ESA with Gaia DR3 data from ESA and the Gaia Data Processing and Analysis Consortium (DPAC), as described in Stellarium's catalog guide.

- Upstream file: https://github.com/Stellarium/stellarium/blob/6606bb0826f0bd45d401fe003757fca1dec7f45e/stars/hip_gaia3/stars_0_0v0_21.cat
- Catalog format and sources: https://github.com/Stellarium/stellarium/blob/6606bb0826f0bd45d401fe003757fca1dec7f45e/guide/app_star_catalogue.tex
- Upstream download list: https://github.com/Stellarium/stellarium/blob/6606bb0826f0bd45d401fe003757fca1dec7f45e/stars/hip_gaia3/defaultStarsConfig.json
- MD5: `0e8b8bb5d177c5caad433569140597e9`

Put additional Stellarium Hipparcos/Gaia DR3 binary star catalogs directly in `config/stellar/stars/`, next to this README, then restart the game. Use catalog types 0, 1 or 2, major version 0, epoch JD 2457389. Older Stellarium catalogs, cross-ID files and non-star catalogs are skipped. Keep only one version of each catalog tier to avoid duplicate stars. Stellar keeps up to the 32,000 brightest records and uses their catalog positions at the reference epoch.

A universe enables the catalog through a background processor: `{ "type": "stellar:star_catalog" }`. The built-in Solar System uses it by default. Each client reads its own files. Use the same files on each client for matching skies. Reinstall the bundled catalog by deleting `.defaults-installed` while the game is closed, then restarting. Any existing files are preserved.

默认星表来自 Stellarium 的 `stars/hip_gaia3`，天体数据来自 ESA 的 Hipparcos 和 Gaia DR3。将同格式的 `.cat` 文件放在这个目录中，重启游戏即可加载。每一档只保留一个版本，避免重复恒星。客户端各自读取本地星表，需要多人画面一致时请使用同一组文件。太阳系配置默认启用星表，其他宇宙可以在背景处理器里加入 `{ "type": "stellar:star_catalog" }`。
