# PureMusic Android (Sonir)

与 [PureMusic (iOS)](https://github.com/Y663431-jpg/PureMusic) 同步的原生 Android 音乐播放器（Kotlin + Jetpack Compose + Media3 ExoPlayer）。

## 当前版本：`3.1.0` (`versionCode: 11`)

### 核心特性（与 iOS 3.1.0 同步）
- **多平台高音质免代理聚合引擎**：酷我车载直连无损 FLAC / 320K MP3（`mobi` + `nmobi` 双节点）+ 网易云 320K 通道 + 自定义 API 扩展，内置 `Range: bytes=0-1023` 探活与原生 `fLaC` 文件头校验。
- **高可靠流式播放（Media3 ExoPlayer + OkHttp）**：直连带自定义 Header 播放，无需本地回环代理端口，支持网络切换自动重连与多候选音质自动故障转移。
- **液态玻璃（Liquid Glass）播放菜单**：播放页「更多」浮动菜单默认采用液态玻璃视觉，并在设置页支持「液态玻璃 / 磨砂玻璃 / 纯色」切换。
- **私人漫游、实时滚动歌词、离线缓存与 JSON 歌单互通**：兼容 iOS 端导出的歌单备份 JSON。

## 编译 APK
推送至 `main` 分支后，GitHub Actions（`.github/workflows/build-apk.yml`）会自动构建并上传 `PureMusic-Android-v3.1.0.apk`。

本地构建：
```bash
./gradlew assembleRelease
```
