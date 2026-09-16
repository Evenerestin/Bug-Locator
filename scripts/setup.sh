#!/usr/bin/env sh
# Downloads the searched repository and the models. Safe to run again.
set -eu
cd "$(dirname "$0")/.."

if [ ! -d data/repo ]; then
  git clone https://github.com/spring-projects/spring-data-jpa.git data/repo
fi

ollama pull embeddinggemma:300m-qat-q4_0
ollama pull qwen3.5:4b

# Only the evaluation needs the reranker.
mkdir -p data/reranker
url=https://huggingface.co/jinaai/jina-reranker-v1-turbo-en/resolve/main
[ -f data/reranker/tokenizer.json ] || curl -fL "$url/tokenizer.json" -o data/reranker/tokenizer.json
[ -f data/reranker/model.onnx ] || {
  curl -fL "$url/onnx/model.onnx" -o data/reranker/model.onnx.part
  mv data/reranker/model.onnx.part data/reranker/model.onnx
}
