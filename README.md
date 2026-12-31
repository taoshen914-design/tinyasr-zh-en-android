# 📴 完全离线 · 免费 · 中英文语音转文字 APK

> **断网也能用，不花一分钱。** TinyASR 装进安卓：中文+英文内置，录音不出手机，无联网权限。

[![License](https://img.shields.io/badge/license-Apache--2.0-blue)](LICENSE)
![Platform](https://img.shields.io/badge/platform-Android%208.0%2B-green)
![Offline](https://img.shields.io/badge/100%25-offline-orange)

## ✨ 特色

- 🇨🇳🇬🇧 **中英文双模型**：中文（简体/繁体）+ 英文，一键切换，不片面
- 📴 **真离线**：APK **没有联网权限**，只申请录音权限，录音不出手机
- 🪶 **小体积**：每个语言模型约 34 MB（Whisper Large v3 要 3.1 GB），整包约 71 MB
- ⚡ **快**：本地实测中文 22 秒语音约 2.7 秒转完，英文 11 秒约 2.3 秒
- 🎧 **两种用法**：现场录音转写，或选择手机里的音频/视频文件转写
- 📋 结果一键复制，带标点

## 📱 界面 / 演示说明

打开 App 就是一个页面，没有多余菜单：

```
┌─────────────────────────┐
│ 🎙 TinyASR 离线语音转文字 │
│ 中文 + 英文 · 完全离线   │
│ [ 中文 ]  [ English ]    │  ← 一键切语言
│ [ ● 开始录音 ]           │  ← 说话，再点停止自动转写
│ [📁 选音频文件] [📋 复制] │
│ ┌─────────────────────┐ │
│ │ 转写结果出现在这里…  │ │
│ └─────────────────────┘ │
└─────────────────────────┘
```

演示流程：选语言 → 点「开始录音」说话 → 再点停止 → 几秒出带标点的文字 → 一键复制。首次用某个语言加载模型要几秒，之后很快。

在线免安装试玩（上游官方）：https://dkaraush.github.io/tinyasr/web/

## 📥 下载（离线 · 免费）

**v1.1 修复 + 签名标识 B站Candy涛哥**：录音改原生 AudioRecord，不再依赖 WebView 麦克风（部分手机开了权限仍报 Could not start audio source）。录音时显示秒数和音量。

Release 里有：**APK**（中英文，约71MB）、**多语言包 zip**（中文/英文/日语/韩语/法语/德语/西语/意语/葡语/俄语/乌克兰语）。

1. 到本仓库 **Releases** 下载 `TinyASR-zh-en-offline.apk`（v1.1）（约 71 MB）
2. 点开安装，系统提示未知来源时允许即可（自签名包，正常提示）
3. 首次打开允许录音权限，选语言就能用；Android 8.0（API 26）以上

> 说明：模型与 APK 是二进制大文件，不进 Git 仓库；APK 放 Releases，模型可按下面脚本从上游下载复现构建。

## 🛠 自己构建

```bash
bash scripts/fetch-models.sh   # 从上游下载中/英文模型 + VAD + WASM 引擎到 app/assets/
bash build.sh                  # 需要本地 Android build-tools + JDK（见脚本内路径）
```

## 📊 实测数据（本地离线，单线程 WASM）

| 语言 | 音频 | 转写耗时 | 备注 |
|---|---|---|---|
| 中文 | 21.96 秒 | 约 2.6 秒（8.4 倍实时） | 连贯带标点，个别字错 |
| 英文 | 10.86 秒 | 约 2.2 秒（4.9 倍实时） | 除合成音色带偏一词外全对 |

官方基准：简体中文 FLEURS 字错率约 10.0%，英文词错率约 7.8%。真人语音、口音、噪声下会比干净语音差。

## 🙏 上游与协议

- 引擎与模型来自 [dkaraush/tinyasr](https://github.com/dkaraush/tinyasr)（Telegram 开源），Apache 2.0
- 中文模型：`zh.tzf.gz`；英文模型在 `en-ru-uk.tzf.gz` 包内（同包带俄语/乌克兰语）
- 本仓库的安卓壳与中文界面为 B站Candy涛哥（taoshen914-design）整理发布，APK 签名标识同为 B站Candy涛哥（v1.1 换签名，旧版需卸载再装），同样 Apache 2.0

## 🏷 分类

Android 应用 · 离线语音识别 · 中英文转写 · 隐私优先 · 免费工具

更多项目见主页：https://github.com/taoshen914-design
