#!/bin/bash
# 下载 TinyASR 中/英文模型、VAD 与 WASM 引擎到 app/assets/（上游 Apache 2.0）
set -euo pipefail
cd "$(dirname "$0")/../app/assets"
base=https://huggingface.co/TelegramMessenger/TinyASR/resolve/main/models
curl -L -o zh.tzfg "$base/zh.tzf.gz"
curl -L -o en-ru-uk.tzfg "$base/en-ru-uk.tzf.gz"
curl -L -o silero_vad.onnxgz "$base/silero_vad.onnx.gz"
echo "模型就绪。tinyasr.wasm 请从上游 https://github.com/dkaraush/tinyasr 获取后放入本目录。"
ls -lh
