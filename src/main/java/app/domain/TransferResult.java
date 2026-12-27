package app.domain;

public record TransferResult(String message, int fromPlayerId, int toPlayerId, PokemonCard card, int fromQuantity, int toQuantity) {
}
