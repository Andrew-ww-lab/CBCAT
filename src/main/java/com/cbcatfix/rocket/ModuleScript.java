package com.cbcatfix.rocket;

import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Numeric subset of Radiologistics Custom Node syntax shared by the editor and server. */
public final class ModuleScript {
    public static final int MAX_LENGTH = 1024;
    private static final int MAX_TOKENS = 192;
    private static final int MAX_DEPTH = 8;
    private static final Set<String> OUTPUTS = Set.of("command", "memory", "out");
    private static final Set<String> INPUTS = Set.of("age", "x", "y", "z", "pitch", "yaw", "speed",
        "connected", "input", "value", "none", "up", "down", "right", "left");
    private static final Set<String> OPERATORS = Set.of("+", "-", "*", "/", ">", "<", ">=", "<=", "==", "!=", "&&", "||");
    private static final Pattern TOKEN = Pattern.compile(
        "\\s+|[a-z]+|[0-9]+(?:\\.[0-9]+)?|==|!=|>=|<=|&&|\\|\\||[{}();=+*/<>!-]");

    private final Matcher tokens;
    private String token;
    private int count;
    private int offset;
    private int line = 1;

    private ModuleScript(String code) {
        tokens = TOKEN.matcher(code);
    }

    /** Zero denotes valid code, including an empty program (plain radio). */
    public static int errorLine(String code) {
        if (code.length() > MAX_LENGTH) return 1;
        ModuleScript parser = new ModuleScript(code);
        try {
            parser.advance();
            parser.statements(0);
            parser.require(parser.token.isEmpty());
            return 0;
        } catch (IllegalArgumentException invalid) {
            return parser.line;
        }
    }

    private void advance() {
        while (tokens.find()) {
            require(tokens.start() == offset);
            offset = tokens.end();
            token = tokens.group();
            if (!token.isBlank()) {
                require(++count <= MAX_TOKENS && token.length() <= 16);
                return;
            }
            line += (int) token.chars().filter(c -> c == '\n').count();
        }
        require(offset == tokens.regionEnd());
        token = "";
    }

    private boolean take(String expected) {
        if (!token.equals(expected)) return false;
        advance();
        return true;
    }

    private static void require(boolean condition) {
        if (!condition) throw new IllegalArgumentException();
    }

    private void statements(int depth) {
        require(depth <= MAX_DEPTH);
        while (!token.isEmpty() && !token.equals("}")) {
            if (take("if")) {
                require(take("("));
                expression(0);
                require(take(")"));
                block(depth + 1);
                if (take("else")) block(depth + 1);
            } else {
                require(OUTPUTS.contains(token));
                advance();
                require(take("="));
                expression(0);
                require(take(";"));
            }
        }
    }

    private void block(int depth) {
        require(take("{"));
        statements(depth);
        require(take("}"));
    }

    private void expression(int depth) {
        require(depth <= MAX_DEPTH);
        while (true) {
            if (!take("-")) take("!");
            if (take("(")) {
                expression(depth + 1);
                require(take(")"));
            } else {
                require(!token.isEmpty() && (Character.isDigit(token.charAt(0))
                    || INPUTS.contains(token) || OUTPUTS.contains(token)));
                advance();
            }
            if (!OPERATORS.contains(token)) return;
            advance();
        }
    }
}
