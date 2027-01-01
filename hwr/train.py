import torch
from torch.nn.functional import affine_grid, cross_entropy, grid_sample, max_pool2d

from dataset import Split, load_digits, load_letters
from model import MODEL_FILE, LetterModel

BATCH_SIZE = 64
EPOCHS = 15
SEED = 0


def load_characters(split: Split) -> tuple[torch.Tensor, torch.Tensor]:
    (letters, letter_labels), (digits, digit_labels) = load_letters(split), load_digits(split)
    return torch.cat([letters, digits]), torch.cat([letter_labels, digit_labels])


def uniform(low: float, high: float, *shape: int, device: torch.device) -> torch.Tensor:
    return torch.rand(shape, device=device) * (high - low) + low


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


@torch.inference_mode()
def evaluate(model: LetterModel, images: torch.Tensor, labels: torch.Tensor) -> tuple[float, float]:
    """Returns the loss and the accuracy."""
    model.eval()
    logits = torch.cat([model(batch) for batch in images.split(1024)])

    loss = cross_entropy(logits, labels).item()
    accuracy = (logits.argmax(1) == labels).float().mean().item()
    return loss, accuracy


def main() -> None:
    torch.manual_seed(SEED)
    device = 'cuda' if torch.cuda.is_available() else 'cpu'

    # Small enough to stay in the memory of the GPU, which is a lot faster than a DataLoader.
    train_images, train_labels = (x.to(device) for x in load_characters('train'))
    test_images, test_labels = (x.to(device) for x in load_characters('test'))

    model = LetterModel().to(device)
    optimizer = torch.optim.Adam(model.parameters())
    scheduler = torch.optim.lr_scheduler.CosineAnnealingLR(optimizer, EPOCHS)

    for epoch in range(1, EPOCHS + 1):
        model.train()
        for batch in torch.randperm(len(train_images), device=device).split(BATCH_SIZE):
            optimizer.zero_grad()
            cross_entropy(model(augment(train_images[batch])), train_labels[batch]).backward()
            optimizer.step()
        scheduler.step()

        loss, accuracy = evaluate(model, test_images, test_labels)
        print(f'Epoch {epoch}/{EPOCHS}: test loss {loss:.4f}, test accuracy {accuracy:.2%}')

    torch.save(model.state_dict(), MODEL_FILE)


if __name__ == '__main__':
    main()
