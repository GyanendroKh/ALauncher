import torch
from torch.nn.functional import affine_grid, cross_entropy, grid_sample, max_pool2d

from dataset import OTHER, load_digits, load_doodles, load_letters, load_strokes
from model import MODEL_FILE, LetterModel
from strokes import distort, draw, scribble, uniform

EPOCHS = 30
SEED = 0

# What a batch is made of. The app draws strokes, so the model has to see strokes that are
# characters as well. It would otherwise only learn to tell images and strokes apart.
IMAGES = 256
STROKES = 128
DOODLES = 48
SCRIBBLES = 32


def augment(images: torch.Tensor) -> torch.Tensor:
    """Rotates, slants, scales and moves every image a bit, and changes how thick the lines are."""
    count, device = len(images), images.device
    images = images.permute(0, 3, 1, 2)

    angle = uniform(-0.2, 0.2, count, device=device)
    slant = uniform(-0.2, 0.2, count, device=device)
    width = uniform(0.95, 1.25, count, device=device)
    height = uniform(0.95, 1.25, count, device=device)
    x, y = uniform(-0.07, 0.07, 2, count, device=device)
    transform = torch.stack(
        [
            torch.stack([width * angle.cos(), slant - angle.sin(), x], -1),
            torch.stack([angle.sin(), height * angle.cos(), y], -1),
        ],
        1,
    )
    grid = affine_grid(transform, list(images.shape), align_corners=False)
    images = grid_sample(images, grid, align_corners=False)

    thicker = max_pool2d(images, 3, stride=1, padding=1)
    thinner = -max_pool2d(-images, 3, stride=1, padding=1)
    amount = uniform(-0.6, 0.6, count, 1, 1, 1, device=device)
    images = torch.lerp(images, torch.where(amount > 0, thicker, thinner), amount.abs())

    return images.permute(0, 2, 3, 1)


def augment_strokes(segments: torch.Tensor) -> torch.Tensor:
    """Returns images of the strokes, every one a bit different."""
    stroke_width = uniform(2.5, 3.5, len(segments), 1, 1, device=segments.device)
    return draw(distort(segments), stroke_width)


@torch.inference_mode()
def get_accuracy(model: LetterModel, images: torch.Tensor, labels: torch.Tensor) -> float:
    model.eval()
    classes = torch.cat([model(batch).argmax(1) for batch in images.split(1024)])
    return (classes == labels).float().mean().item()


def main() -> None:
    torch.manual_seed(SEED)
    device = torch.device('cuda' if torch.cuda.is_available() else 'cpu')

    # Small enough to stay in the memory of the GPU, which is a lot faster than a DataLoader.
    letters, digits = load_letters('train'), load_digits('train')
    images = torch.cat([letters[0], digits[0]]).to(device)
    image_labels = torch.cat([letters[1], digits[1]]).to(device)
    strokes, stroke_labels = (x.to(device) for x in load_strokes('train'))
    doodles = load_doodles('train').to(device)
    others = torch.full((DOODLES + SCRIBBLES,), OTHER, device=device)

    test_strokes, test_stroke_labels = load_strokes('test')
    test_doodles = load_doodles('test')
    tests = {
        'letters': load_letters('test'),
        'digits': load_digits('test'),
        'strokes': (draw(test_strokes), test_stroke_labels),
        'doodles': (draw(test_doodles), torch.full((len(test_doodles),), OTHER)),
    }
    tests = {name: (x.to(device), y.to(device)) for name, (x, y) in tests.items()}

    model = LetterModel().to(device)
    optimizer = torch.optim.Adam(model.parameters())
    scheduler = torch.optim.lr_scheduler.CosineAnnealingLR(optimizer, EPOCHS)

    for epoch in range(1, EPOCHS + 1):
        model.train()
        for batch in torch.randperm(len(images), device=device).split(IMAGES):
            stroke_batch = torch.randint(len(strokes), (STROKES,), device=device)
            doodle_batch = torch.randint(len(doodles), (DOODLES,), device=device)
            drawn = [strokes[stroke_batch], doodles[doodle_batch], scribble(SCRIBBLES, device)]

            inputs = torch.cat([augment(images[batch]), augment_strokes(torch.cat(drawn))])
            labels = torch.cat([image_labels[batch], stroke_labels[stroke_batch], others])

            optimizer.zero_grad()
            cross_entropy(model(inputs), labels).backward()
            optimizer.step()
        scheduler.step()

        accuracies = [f'{name} {get_accuracy(model, *test):.1%}' for name, test in tests.items()]
        print(f'Epoch {epoch}/{EPOCHS}: {", ".join(accuracies)}', flush=True)

    torch.save(model.state_dict(), MODEL_FILE)


if __name__ == '__main__':
    main()
