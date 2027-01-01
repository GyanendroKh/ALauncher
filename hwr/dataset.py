"""Reads the datasets, README.md says where they come from."""

import gzip
import json
import math
from collections.abc import Sequence
from itertools import pairwise
from pathlib import Path
from typing import Literal

import numpy as np
import torch
from torch.nn.functional import interpolate

IMAGE_SIZE = 28
# The app relies on this order.
CHARACTERS = 'ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789'
# The class of everything that is not a character.
OTHER = len(CHARACTERS)

DATASET_DIR = Path(__file__).parent / 'dataset'
# Width or height of the characters in EMNIST, whichever is larger. It is 20 in MNIST.
CHARACTER_SIZE = 24
MAX_SEGMENTS = 96

# Only used for testing, to find out about things that the model has never seen.
TEST_DOODLES = {
    'angel', 'ant', 'bathtub', 'beach', 'bee', 'campfire', 'crocodile', 'hot air balloon', 'key',
    'lobster', 'scissors', 'submarine', 'whale',
}  # fmt: skip

type Split = Literal['train', 'test']
type Point = tuple[float, float]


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


def to_segments(strokes: Sequence[Sequence[Point]]) -> np.ndarray:
    """Returns line segments, see strokes.py. Leaves out points when there are too many of them."""
    step = math.ceil(sum(map(len, strokes)) / MAX_SEGMENTS)

    segments = []
    for stroke in strokes:
        points = [*stroke[:-1:step], stroke[-1]]
        # A dot is a segment as well.
        segments += pairwise(points) if len(points) > 1 else [(points[0], points[0])]

    segments = np.array(segments[:MAX_SEGMENTS], dtype=np.float32)
    return np.resize(segments, (MAX_SEGMENTS, 2, 2))


def load_strokes(split: Split) -> tuple[torch.Tensor, torch.Tensor]:
    """Returns the characters of UJI Pen Characters as line segments, and their classes."""
    drawings, labels = [], []
    with gzip.open(DATASET_DIR / 'uji/ujipenchars2.txt.gz', 'rt', encoding='utf-8') as file:
        for line in file:
            if not line.startswith('WORD'):
                continue

            # See uji2.names of the dataset for the format. The writers are split by it as well.
            _, character, session = line.split()
            strokes = []
            for _ in range(int(next(file).split()[1])):
                values = [float(x) for x in next(file).split('#')[1].split()]
                strokes.append(list(zip(values[::2], values[1::2], strict=True)))

            character = character.upper()
            if session.startswith('trn') == (split == 'train') and character in CHARACTERS:
                drawings.append(to_segments(strokes))
                labels.append(CHARACTERS.index(character))

    return torch.from_numpy(np.stack(drawings)), torch.tensor(labels)


def load_doodles(split: Split) -> torch.Tensor:
    """Returns drawings of Quick, Draw! that are no characters as line segments."""
    drawings = []
    with gzip.open(DATASET_DIR / 'quickdraw/doodles.ndjson.gz', 'rt') as file:
        for doodle in map(json.loads, file):
            if (doodle['word'] in TEST_DOODLES) == (split == 'test'):
                strokes = [list(zip(*stroke, strict=True)) for stroke in doodle['drawing']]
                drawings.append(to_segments(strokes))

    return torch.from_numpy(np.stack(drawings))
