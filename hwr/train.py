import torch
from torch.nn.functional import cross_entropy

from dataset import Split, load_digits, load_letters
from model import MODEL_FILE, LetterModel

BATCH_SIZE = 64
EPOCHS = 15
SEED = 0


def load_characters(split: Split) -> tuple[torch.Tensor, torch.Tensor]:
    (letters, letter_labels), (digits, digit_labels) = load_letters(split), load_digits(split)
    return torch.cat([letters, digits]), torch.cat([letter_labels, digit_labels])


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
            cross_entropy(model(train_images[batch]), train_labels[batch]).backward()
            optimizer.step()
        scheduler.step()

        loss, accuracy = evaluate(model, test_images, test_labels)
        print(f'Epoch {epoch}/{EPOCHS}: test loss {loss:.4f}, test accuracy {accuracy:.2%}')

    torch.save(model.state_dict(), MODEL_FILE)


if __name__ == '__main__':
    main()
