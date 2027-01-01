# hwr

Trains the model that recognizes the letters and digits drawn in the launcher, and whether it is
something else, with PyTorch. Needs [uv](https://docs.astral.sh/uv/).

```sh
uv run train.py               # Trains the model for a few minutes, and saves it as model.pt
uv run infer.py               # Shows what the model thinks of a random letter or digit
uv run convert_to_tflite.py   # Replaces the model of the app
```

The app only has the ops that the model uses. Build the native library again when they change, see
[litert/Dockerfile](../litert/Dockerfile).

```sh
uv run ruff format
uv run ruff check
uv run pyrefly check
```

## Datasets

- `emnist`: images of letters, from [EMNIST](https://www.nist.gov/itl/products-and-services/emnist-dataset).
- `mnist`: images of digits, from MNIST.
- `uji`: letters and digits as strokes, from
  [UJI Pen Characters 2](https://archive.ics.uci.edu/dataset/177/uji+pen+characters+version+2) by
  F. Prat, M. J. Castro, D. Llorens, A. Marzal and J. M. Vilar
  ([CC BY 4.0](https://creativecommons.org/licenses/by/4.0/)). Drawn the same way as in the app, which
  makes it the best indication of how good the model is.
- `quickdraw`: doodles that are neither letters nor digits, from
  [Quick, Draw!](https://github.com/googlecreativelab/quickdraw-dataset) by Google
  ([CC BY 4.0](https://creativecommons.org/licenses/by/4.0/)). The first 250 drawings that were
  recognized, of 87 categories that don't look like a character.

Random scribbles are made up while training, and all of the images and strokes are distorted
differently every time.
