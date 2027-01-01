"""Converts the trained model for LetterClassifier in the app."""

from pathlib import Path

import litert_torch
import torch
from litert_quantizer import qtyping, quantizer
from torch import nn

from dataset import IMAGE_SIZE
from model import load_model

# The app only has the ops that this model uses, run litert/Dockerfile again when they change.
TFLITE_MODEL_FILE = Path(__file__).parent.parent / 'app/src/main/assets/letters.tflite'


def main() -> None:
    # The app wants probabilities, and classifies one letter at a time.
    model = nn.Sequential(load_model(), nn.Softmax(1)).eval()
    image = torch.zeros(1, IMAGE_SIZE, IMAGE_SIZE, 1)
    float_model = litert_torch.convert(model, (image,)).model_content()

    # Half the size, with the same accuracy.
    converter = quantizer.Quantizer(float_model)
    converter.add_weight_only_config(
        regex='.*',
        operation_name=qtyping.TFLOperationName.ALL_SUPPORTED,
        num_bits=16,
        algorithm_key=quantizer.AlgorithmName.FLOAT_CASTING,
    )
    converter.quantize().export_model(TFLITE_MODEL_FILE, overwrite=True)


if __name__ == '__main__':
    main()
