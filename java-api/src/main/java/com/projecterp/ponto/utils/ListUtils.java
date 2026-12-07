package com.projecterp.ponto.utils;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntFunction;
import java.util.function.IntPredicate;

/* Buscas e conversões de listas por posição (as que antes eram laços com índice espalhados pelos services). */
public final class ListUtils {
    private ListUtils() {}

    /** primeira posição em [0, size) que satisfaz o teste; -1 quando nenhuma (findIndex do JS) */
    public static int indexWhere(int size, IntPredicate test) {
        for (int i = 0; i < size; i++) if (test.test(i)) return i;
        return -1;
    }

    /** última posição em [0, size) que satisfaz o teste; -1 quando nenhuma (findLastIndex do JS) */
    public static int lastIndexWhere(int size, IntPredicate test) {
        for (int i = size - 1; i >= 0; i--) if (test.test(i)) return i;
        return -1;
    }

    /** lista com value(i) para i em [0, n), na ordem */
    public static <T> List<T> generate(int n, IntFunction<T> value) {
        List<T> o = new ArrayList<>(n);
        for (int i = 0; i < n; i++) o.add(value.apply(i));
        return o;
    }

    /** a lista em blocos consecutivos de até size itens (visões subList, na ordem); o último pode ser menor */
    public static <T> List<List<T>> chunks(List<T> l, int size) {
        List<List<T>> o = new ArrayList<>();
        for (int i = 0; i < l.size(); i += size) o.add(l.subList(i, Math.min(l.size(), i + size)));
        return o;
    }
}
