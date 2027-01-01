# hwr

Trains the model that recognizes the letters drawn in the launcher, with PyTorch and the letters of
[EMNIST](https://www.nist.gov/itl/products-and-services/emnist-dataset). Needs
[uv](https://docs.astral.sh/uv/).

```sh
uv run train.py               # Trains the model, and saves it as model.pt
uv run infer.py               # Shows what the model thinks of a random letter
uv run convert_to_tflite.py   # Replaces the model of the app
```

The app only has the ops that the model uses. Build the native library again when they change, see
[litert/Dockerfile](../litert/Dockerfile).

```sh
uv run ruff format
uv run ruff check
uv run pyrefly check
```
