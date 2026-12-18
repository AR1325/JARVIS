#!/usr/bin/env python3
"""Generate the Sherpa-ONNX BPE keyword file for the custom Jarvis wake word."""

from __future__ import annotations

import argparse
import hashlib
import urllib.request
from pathlib import Path

MODEL_URL = (
    "https://huggingface.co/jguerrisi/"
    "sherpa-onnx-kws-zipformer-es-3M-2026-08-08/"
    "resolve/d4fa6bd/bpe.model"
)
EXPECTED_SHA256 = "21661e7892f33bd7495bea5f319f6edf45eed681c1f5afbc0a275b5d30625838"


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--output", default="app/src/main/assets/jarvis_wake/keywords.txt")
    parser.add_argument("--cache", default=".cache/jarvis-wake/bpe.model")
    parser.add_argument(
        "--check",
        action="store_true",
        help="Verify the committed asset instead of overwriting it.",
    )
    args = parser.parse_args()

    from sentencepiece import SentencePieceProcessor

    cache_path = Path(args.cache)
    cache_path.parent.mkdir(parents=True, exist_ok=True)
    if not cache_path.exists():
        request = urllib.request.Request(
            MODEL_URL, headers={"User-Agent": "JARVIS-build/0.3"}
        )
        with urllib.request.urlopen(request, timeout=60) as response:
            cache_path.write_bytes(response.read())

    digest = hashlib.sha256(cache_path.read_bytes()).hexdigest()
    if digest != EXPECTED_SHA256:
        raise RuntimeError(
            f"Unexpected BPE model SHA-256: {digest}. Expected {EXPECTED_SHA256}."
        )

    processor = SentencePieceProcessor(model_file=str(cache_path))
    pieces = processor.encode("jarvis", out_type=str)
    if not pieces:
        raise RuntimeError("SentencePiece produced no pieces for 'jarvis'.")

    line = f" | {' '.join(pieces)} @jarvis\n"
    output = Path(args.output)
    if args.check:
        if not output.is_file():
            raise RuntimeError(f"Committed wake-word asset is missing: {output}")
        current = output.read_text(encoding="utf-8")
        if current != line:
            raise RuntimeError(
                "Committed wake-word asset does not match the pinned BPE tokenizer. "
                f"Expected {line.strip()!r}, got {current.strip()!r}."
            )
        print(f"Verified wake-word phrase: {line.strip()}")
        print(f"Asset: {output}")
    else:
        output.parent.mkdir(parents=True, exist_ok=True)
        output.write_text(line, encoding="utf-8")
        print(f"Generated wake-word phrase: {line.strip()}")
        print(f"Output: {output}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
