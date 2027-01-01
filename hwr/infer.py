"""Shows a letter of the test data and what the model thinks it is."""

import argparse
import random

import matplotlib.pyplot as plt
import torch

from dataset import LETTERS, load_letters
from model import load_model


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('index', type=int, nargs='?', help='a random one by default')
    index = parser.parse_args().index

    images, labels = load_letters('test')
    if index is None:
        index = random.randrange(len(images))

    with torch.inference_mode():
        probabilities = load_model()(images[index : index + 1]).softmax(1)[0]

    guesses = ', '.join(
        f'{LETTERS[letter]} {probabilities[letter]:.1%}' for letter in probabilities.topk(3).indices
    )
    print(f'Image {index} is {LETTERS[labels[index]]}, the model says: {guesses}')

    plt.imshow(images[index], cmap='gray')
    plt.title(guesses)
    plt.show()


if __name__ == '__main__':
    main()
