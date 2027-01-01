from pathlib import Path

import torch
from torch import nn

from dataset import CHARACTERS

MODEL_FILE = Path(__file__).parent / 'model.pt'


class LetterModel(nn.Module):
    """Takes images of (batch, height, width, 1) and returns the logits of each class.

    These are the characters, followed by one for everything else.
    """

    def __init__(self, dropout: float = 0.25) -> None:
        super().__init__()

        self.convolutions = nn.Sequential(
            nn.Conv2d(1, 24, kernel_size=6, bias=False),
            nn.BatchNorm2d(24),
            nn.ReLU(),
            nn.Dropout(dropout),
            nn.Conv2d(24, 48, kernel_size=5, stride=2, bias=False),
            nn.BatchNorm2d(48),
            nn.ReLU(),
            nn.Dropout(dropout),
            nn.Conv2d(48, 64, kernel_size=4, stride=2, bias=False),
            nn.BatchNorm2d(64),
            nn.ReLU(),
            nn.Dropout(dropout),
        )
        self.classifier = nn.Sequential(
            nn.Linear(64 * 4 * 4, 200, bias=False),
            nn.BatchNorm1d(200),
            nn.ReLU(),
            nn.Dropout(dropout),
            nn.Linear(200, len(CHARACTERS) + 1),
        )

    def forward(self, images: torch.Tensor) -> torch.Tensor:
        # LiteRT keeps the channels last. Flattening them in that order as well saves it from having
        # to transpose anything.
        x = self.convolutions(images.permute(0, 3, 1, 2))
        return self.classifier(x.permute(0, 2, 3, 1).flatten(1))


def load_model() -> LetterModel:
    """Returns the trained model, ready to be used."""
    model = LetterModel()
    model.load_state_dict(torch.load(MODEL_FILE, map_location='cpu', weights_only=True))
    return model.eval()
