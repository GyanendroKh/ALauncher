"""Reads the datasets, README.md says where they come from."""

import gzip
from pathlib import Path
from typing import Literal

import numpy as np
import torch
from torch.nn.functional import interpolate

IMAGE_SIZE = 28
# The app relies on this order.
CHARACTERS = 'ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789'

DATASET_DIR = Path(__file__).parent / 'dataset'
# Width or height of the characters in EMNIST, whichever is larger. It is 20 in MNIST.
CHARACTER_SIZE = 24

type Split = Literal['train', 'test']


def read_idx(path: Path) -> np.ndarray:
    """Reads a file in the format of MNIST: a header, which ends with the shape, and the bytes."""
    with gzip.open(path) as file:
        data = file.read()

    dimensions = data[3]
    shape = np.frombuffer(data, dtype='>u4', count=dimensions, offset=4)
    return np.frombuffer(data, dtype=np.uint8, offset=4 + 4 * dimensions).reshape(shape)


def read_images(name: str) -> tuple[torch.Tensor, torch.Tensor]:
    """Returns the images, (count, height, width) from 0 to 1, and their labels."""
    images = read_idx(DATASET_DIR / f'{name}-images-idx3-ubyte.gz').astype(np.float32) / 255
    labels = read_idx(DATASET_DIR / f'{name}-labels-idx1-ubyte.gz').astype(np.int64)
    return torch.from_numpy(images), torch.from_numpy(labels)


def fit(image: torch.Tensor) -> torch.Tensor:
    """Scales and centers a character, for it to be as large as those of EMNIST."""
    rows, columns = (image > 0.1).nonzero(as_tuple=True)
    image = image[rows.min() : rows.max() + 1, columns.min() : columns.max() + 1]

    scale = CHARACTER_SIZE / max(image.shape)
    height, width = (max(1, round(size * scale)) for size in image.shape)
    image = interpolate(image[None, None], (height, width), mode='bilinear')[0, 0]

    top, left = (IMAGE_SIZE - height) // 2, (IMAGE_SIZE - width) // 2
    result = torch.zeros(IMAGE_SIZE, IMAGE_SIZE)
    result[top : top + height, left : left + width] = image
    return result


def load_letters(split: Split) -> tuple[torch.Tensor, torch.Tensor]:
    """Returns the images of EMNIST, (count, height, width, 1), and their classes."""
    images, labels = read_images(f'emnist/emnist-letters-{split}')
    # The images are stored column by column, and the labels start at 1.
    return images.transpose(1, 2)[..., None], labels - 1


def load_digits(split: Split) -> tuple[torch.Tensor, torch.Tensor]:
    """Returns the images of MNIST, (count, height, width, 1), and their classes."""
    images, labels = read_images(f'mnist/{"train" if split == "train" else "t10k"}')
    return torch.stack([fit(image) for image in images])[..., None], labels + CHARACTERS.index('0')
