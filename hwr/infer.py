"""Shows a letter or digit of the test data and what the model thinks it is."""

import argparse
import random

import matplotlib.pyplot as plt
import torch

from dataset import CHARACTERS, load_digits, load_letters
from model import load_model

# In the order of the classes.
NAMES = [*CHARACTERS, 'something else']


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('index', type=int, nargs='?', help='a random one by default')
    index = parser.parse_args().index

    letters, digits = load_letters('test'), load_digits('test')
    images, labels = torch.cat([letters[0], digits[0]]), torch.cat([letters[1], digits[1]])
    if index is None:
        index = random.randrange(len(images))

    with torch.inference_mode():
        probabilities = load_model()(images[index : index + 1]).softmax(1)[0]

    guesses = ', '.join(
        f'{NAMES[index]} {probabilities[index]:.1%}' for index in probabilities.topk(3).indices
    )
    print(f'Image {index} is {NAMES[labels[index]]}, the model says: {guesses}')

    plt.imshow(images[index], cmap='gray')
    plt.title(guesses)
    plt.show()


if __name__ == '__main__':
    main()
