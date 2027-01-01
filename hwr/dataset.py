"""Reads the letters of EMNIST: https://www.nist.gov/itl/products-and-services/emnist-dataset"""

import gzip
from pathlib import Path
from typing import Literal

import numpy as np
import torch

IMAGE_SIZE = 28
LETTERS = 'ABCDEFGHIJKLMNOPQRSTUVWXYZ'

DATASET_DIR = Path(__file__).parent / 'dataset' / 'emnist'


def read_idx(path: Path) -> np.ndarray:
    """Reads a file in the format of MNIST: a header, which ends with the shape, and the bytes."""
    with gzip.open(path) as file:
        data = file.read()

    dimensions = data[3]
    shape = np.frombuffer(data, dtype='>u4', count=dimensions, offset=4)
    return np.frombuffer(data, dtype=np.uint8, offset=4 + 4 * dimensions).reshape(shape)


def load_letters(split: Literal['train', 'test']) -> tuple[torch.Tensor, torch.Tensor]:
    """Returns the images, (count, height, width, 1) from 0 to 1, and the index of their letters."""
    images = read_idx(DATASET_DIR / f'emnist-letters-{split}-images-idx3-ubyte.gz')
    labels = read_idx(DATASET_DIR / f'emnist-letters-{split}-labels-idx1-ubyte.gz')

    # The images are stored column by column, and the labels start at 1.
    images = images.transpose(0, 2, 1)[..., np.newaxis].astype(np.float32) / 255
    labels = labels.astype(np.int64) - 1

    return torch.from_numpy(images), torch.from_numpy(labels)
