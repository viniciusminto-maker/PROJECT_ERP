package com.projecterp.ponto.utils;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class ListUtilsTest {
    @Test
    void indexWhereFindsTheFirstMatch() {
        List<Integer> l = List.of(5, 8, 3, 8, 1);
        assertEquals(1, ListUtils.indexWhere(l.size(), i -> l.get(i) == 8));
        assertEquals(0, ListUtils.indexWhere(l.size(), i -> true));
        assertEquals(-1, ListUtils.indexWhere(l.size(), i -> l.get(i) > 100));
        assertEquals(-1, ListUtils.indexWhere(0, i -> true));
    }

    @Test
    void lastIndexWhereFindsTheLastMatch() {
        List<Integer> l = List.of(5, 8, 3, 8, 1);
        assertEquals(3, ListUtils.lastIndexWhere(l.size(), i -> l.get(i) == 8));
        assertEquals(4, ListUtils.lastIndexWhere(l.size(), i -> true));
        assertEquals(-1, ListUtils.lastIndexWhere(l.size(), i -> l.get(i) > 100));
        assertEquals(-1, ListUtils.lastIndexWhere(0, i -> true));
    }

    @Test
    void searchesStopAtTheFirstMatch() {
        List<Integer> seen = new ArrayList<>();
        ListUtils.indexWhere(5, i -> {
            seen.add(i);
            return i == 2;
        });
        assertEquals(List.of(0, 1, 2), seen);
        seen.clear();
        ListUtils.lastIndexWhere(5, i -> {
            seen.add(i);
            return i == 3;
        });
        assertEquals(List.of(4, 3), seen);
    }

    @Test
    void generateFollowsTheIndex() {
        assertEquals(List.of("0", "1", "2"), ListUtils.generate(3, String::valueOf));
        assertEquals(List.of(), ListUtils.generate(0, String::valueOf));
    }

    @Test
    void chunksSplitInOrder() {
        List<Integer> l = List.of(1, 2, 3, 4, 5);
        assertEquals(List.of(List.of(1, 2), List.of(3, 4), List.of(5)), ListUtils.chunks(l, 2));
        assertEquals(List.of(List.of(1, 2, 3, 4, 5)), ListUtils.chunks(l, 5));
        assertEquals(List.of(List.of(1, 2, 3, 4, 5)), ListUtils.chunks(l, 2000));
        assertEquals(List.of(), ListUtils.chunks(List.of(), 3));
    }
}
