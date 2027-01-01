"""Draws strokes the way LetterRasterizer of the app does, and makes up strokes to train with.

Strokes are tensors of line segments, (batch, segments, 2 ends, x and y). Shorter drawings repeat
one of their segments, which doesn't change what they look like.
"""

import math

import torch

from dataset import IMAGE_SIZE

# The same as in LetterRasterizer.
LETTER_SIZE = 24
STROKE_WIDTH = 3

# How long the line of a scribble is at least, compared to the diagonal of its bounds. Characters
# stay below that, the longest ones are about 4.
MIN_SCRIBBLE_LENGTH = 5


def get_bounds(segments: torch.Tensor) -> tuple[torch.Tensor, torch.Tensor]:
    """Returns the top left and the bottom right corner, (batch, 1, 1, 2)."""
    return segments.amin((1, 2), keepdim=True), segments.amax((1, 2), keepdim=True)


def draw(segments: torch.Tensor, stroke_width: torch.Tensor | float = STROKE_WIDTH) -> torch.Tensor:
    """Returns images of (batch, height, width, 1) from 0 to 1.

    The width may be different for every drawing, (batch, 1, 1).
    """
    top_left, bottom_right = get_bounds(segments)
    extent = (bottom_right - top_left).amax(-1, keepdim=True).clamp(min=1e-6)
    scale = (LETTER_SIZE - STROKE_WIDTH) / extent
    segments = (segments - (top_left + bottom_right) / 2) * scale + IMAGE_SIZE / 2

    # The distance of the center of each pixel to the closest segment.
    axis = torch.arange(IMAGE_SIZE, device=segments.device) + 0.5
    pixels = torch.stack(torch.meshgrid(axis, axis, indexing='xy'), -1).view(1, -1, 1, 2)
    start, end = segments[:, None, :, 0], segments[:, None, :, 1]
    line = end - start
    position = ((pixels - start) * line).sum(-1) / line.square().sum(-1).clamp(min=1e-6)
    closest = start + position.clamp(0, 1)[..., None] * line
    distance = (pixels - closest).square().sum(-1).amin(-1).sqrt().view(-1, IMAGE_SIZE, IMAGE_SIZE)

    return (stroke_width / 2 + 0.5 - distance).clamp(0, 1)[..., None]


def uniform(low: float, high: float, *shape: int, device: torch.device) -> torch.Tensor:
    return torch.rand(shape, device=device) * (high - low) + low


def distort(segments: torch.Tensor) -> torch.Tensor:
    """Rotates, slants, stretches and bends every drawing a bit."""
    count, device = len(segments), segments.device

    top_left, bottom_right = get_bounds(segments)
    extent = (bottom_right - top_left).amax(-1, keepdim=True).clamp(min=1e-6)
    segments = (segments - (top_left + bottom_right) / 2) / extent

    for _ in range(2):
        frequency = uniform(-1, 1, count, 1, 2, 2, device=device)
        phase = uniform(0, 1, count, 1, 1, 2, device=device)
        amplitude = uniform(0, 0.04, count, 1, 1, 2, device=device)
        wave = torch.sin(2 * math.pi * ((segments @ frequency) + phase))
        segments = segments + amplitude * wave

    angle = uniform(-0.25, 0.25, count, device=device)
    slant = uniform(-0.25, 0.25, count, device=device)
    stretch = uniform(-0.3, 0.3, count, device=device).exp()
    rows = [
        torch.stack([stretch * angle.cos(), angle.sin()], -1),
        torch.stack([stretch * (slant - angle.sin()), angle.cos()], -1),
    ]
    return segments @ torch.stack(rows, 1)[:, None]


def scribble(count: int, device: torch.device, segments: int = 96) -> torch.Tensor:
    """Returns random lines, half of them round and half of them jagged."""
    scribbles = torch.empty(0, segments, 2, 2, device=device)

    while len(scribbles) < count:
        time = torch.linspace(0, 1, segments + 1, device=device)

        harmonics = torch.arange(1, 7, device=device)
        phase = uniform(0, 1, count, 1, 2, 6, device=device)
        # The higher ones are weaker, or else all of the scribbles would be a dense knot.
        weight = torch.randn(count, 1, 2, 6, device=device) / harmonics.sqrt()
        angle = 2 * math.pi * (time[:, None, None] * harmonics + phase)
        round_lines = (weight * angle.sin()).sum(-1)

        corners = torch.rand(count, 16, 2, device=device)
        position = time * uniform(5, 15, count, 1, device=device)
        index = position.long().clamp(max=14)[..., None].expand(-1, -1, 2)
        jagged_lines = torch.lerp(
            corners.gather(1, index), corners.gather(1, index + 1), position[..., None] % 1
        )

        points = torch.cat([round_lines, jagged_lines])
        lines = torch.stack([points[:, :-1], points[:, 1:]], 2)
        length = (lines[:, :, 1] - lines[:, :, 0]).norm(dim=-1).sum(1)
        top_left, bottom_right = get_bounds(lines)
        diagonal = (bottom_right - top_left).norm(dim=-1).flatten()
        lines = lines[length > MIN_SCRIBBLE_LENGTH * diagonal]
        scribbles = torch.cat([scribbles, lines[torch.randperm(len(lines), device=device)]])

    return scribbles[:count]
