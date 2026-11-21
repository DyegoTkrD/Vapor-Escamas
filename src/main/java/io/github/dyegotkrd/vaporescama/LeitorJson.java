package io.github.dyegotkrd.vaporescama;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Leitor dos dados do mod (máquinas, chefões, esquiva): cada campo obrigatório, com faixa declarada, e o erro diz o
 * caminho completo do campo ({@code ataques.cauda.forma.alcance}). Gson puro, sem classe do jogo (PLAN-0005).
 * Campo a mais no JSON não é erro: como todo campo é obrigatório, um nome errado aparece como "faltando".
 */
public final class LeitorJson {
    private final JsonObject json;
    private final String caminho;

    public LeitorJson(JsonObject json) {
        this(json, "");
    }

    private LeitorJson(JsonObject json, String caminho) {
        this.json = json;
        this.caminho = caminho;
    }

    /** Lê a raiz de um arquivo; o que não for objeto é recusado. */
    public static LeitorJson de(JsonElement json) {
        if (json == null || !json.isJsonObject()) {
            throw new IllegalArgumentException("o arquivo precisa ser um objeto JSON");
        }
        return new LeitorJson(json.getAsJsonObject());
    }

    private String nome(String campo) {
        return caminho.isEmpty() ? campo : caminho + "." + campo;
    }

    public IllegalArgumentException erro(String campo, String motivo) {
        return new IllegalArgumentException("campo '" + nome(campo) + "' " + motivo);
    }

    public boolean tem(String campo) {
        return json.has(campo);
    }

    public Set<String> chaves() {
        return json.keySet();
    }

    private JsonElement exigir(String campo) {
        JsonElement e = json.get(campo);
        if (e == null || e.isJsonNull()) {
            throw erro(campo, "faltando");
        }
        return e;
    }

    private static boolean numerico(JsonElement e) {
        return e.isJsonPrimitive() && e.getAsJsonPrimitive().isNumber();
    }

    /** Número em [min, max]. */
    public double numero(String campo, double min, double max) {
        JsonElement e = exigir(campo);
        if (!numerico(e)) {
            throw erro(campo, "não é número");
        }
        double v = e.getAsDouble();
        if (!Double.isFinite(v) || v < min || v > max) {
            throw erro(campo, "fora da faixa [" + min + ", " + max + "]: " + v);
        }
        return v;
    }

    /** Número ≥ 0, o caso comum. */
    public double numero(String campo) {
        return numero(campo, 0, Double.MAX_VALUE);
    }

    /** Número > 0. */
    public double positivo(String campo) {
        double v = numero(campo);
        if (v <= 0) {
            throw erro(campo, "precisa ser maior que 0: " + v);
        }
        return v;
    }

    /** Qualquer número finito (posições e ângulos, que podem ser negativos). */
    public double real(String campo) {
        return numero(campo, -Double.MAX_VALUE, Double.MAX_VALUE);
    }

    /** Número entre 0 e 1. */
    public double fracao(String campo) {
        return numero(campo, 0, 1);
    }

    /** Inteiro ≥ {@code min} (ticks, FE, contagens). */
    public int inteiro(String campo, int min) {
        double v = numero(campo, min, Integer.MAX_VALUE);
        if (v != Math.floor(v)) {
            throw erro(campo, "precisa ser inteiro: " + v);
        }
        return (int) v;
    }

    public boolean booleano(String campo) {
        JsonElement e = exigir(campo);
        if (!e.isJsonPrimitive() || !e.getAsJsonPrimitive().isBoolean()) {
            throw erro(campo, "não é true nem false");
        }
        return e.getAsBoolean();
    }

    public String texto(String campo) {
        JsonElement e = exigir(campo);
        if (!e.isJsonPrimitive() || !e.getAsJsonPrimitive().isString()) {
            throw erro(campo, "não é texto");
        }
        return e.getAsString();
    }

    public LeitorJson objeto(String campo) {
        JsonElement e = exigir(campo);
        if (!e.isJsonObject()) {
            throw erro(campo, "não é objeto");
        }
        return new LeitorJson(e.getAsJsonObject(), nome(campo));
    }

    private JsonArray array(String campo) {
        JsonElement e = exigir(campo);
        if (!e.isJsonArray()) {
            throw erro(campo, "não é lista");
        }
        return e.getAsJsonArray();
    }

    /** Lista de objetos; cada um com o caminho {@code campo[i]}. */
    public List<LeitorJson> lista(String campo) {
        JsonArray a = array(campo);
        List<LeitorJson> saida = new ArrayList<>();
        for (int i = 0; i < a.size(); i++) {
            if (!a.get(i).isJsonObject()) {
                throw erro(campo + "[" + i + "]", "não é objeto");
            }
            saida.add(new LeitorJson(a.get(i).getAsJsonObject(), nome(campo + "[" + i + "]")));
        }
        return saida;
    }

    /** Lista de textos (pode ser vazia); cada item com o caminho {@code campo[i]} (PLAN-0037: dimensões da montaria). */
    public List<String> textos(String campo) {
        JsonArray a = array(campo);
        List<String> saida = new ArrayList<>();
        for (int i = 0; i < a.size(); i++) {
            if (!a.get(i).isJsonPrimitive() || !a.get(i).getAsJsonPrimitive().isString()) {
                throw erro(campo + "[" + i + "]", "não é texto");
            }
            saida.add(a.get(i).getAsString());
        }
        return List.copyOf(saida);
    }

    /** Lista de exatamente {@code quantos} inteiros ≥ {@code min}. */
    public int[] inteiros(String campo, int quantos, int min) {
        JsonArray a = array(campo);
        if (a.size() != quantos) {
            throw erro(campo, "precisa de " + quantos + " números, tem " + a.size());
        }
        JsonObject itens = new JsonObject();
        for (int i = 0; i < quantos; i++) {
            itens.add(campo + "[" + i + "]", a.get(i));
        }
        LeitorJson l = new LeitorJson(itens, caminho);
        int[] saida = new int[quantos];
        for (int i = 0; i < quantos; i++) {
            saida[i] = l.inteiro(campo + "[" + i + "]", min);
        }
        return saida;
    }
}
