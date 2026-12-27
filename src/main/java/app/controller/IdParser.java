package app.controller;

import app.ApiException;

final class IdParser {
    private IdParser() {
    }

    static int parse(String v) {
        try {
            int id = Integer.parseInt(v);
            if (id <= 0) throw new NumberFormatException();
            return id;
        }
        catch (NumberFormatException e) {
            throw new ApiException(400, "INVALID_ID", "ID должен быть положительным целым числом");
        }
    }
}
