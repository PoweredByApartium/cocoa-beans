package net.apartium.cocoabeans.commands.parsers;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class ParserLayersTest {

    private static final IntParser METHOD_PARSER = new IntParser(0, "x");
    private static final IntParser CLASS_PARSER = new IntParser(0, "x");
    private static final IntParser MANAGER_PARSER = new IntParser(0, "x");

    private static ParserLayers all(ParserLayer current) {
        // given out of order on purpose
        return ParserLayers.of(current, List.of(
                new LayeredParser(ParserLayer.MANAGER, MANAGER_PARSER),
                new LayeredParser(ParserLayer.METHOD, METHOD_PARSER),
                new LayeredParser(ParserLayer.CLASS, CLASS_PARSER)
        ));
    }

    @Test
    void streamIsNarrowestFirst() {
        assertEquals(
                List.of(ParserLayer.METHOD, ParserLayer.CLASS, ParserLayer.MANAGER),
                all(ParserLayer.METHOD).stream().map(LayeredParser::layer).toList()
        );
    }

    @Test
    void firstIsTheNarrowest() {
        assertSame(METHOD_PARSER, all(ParserLayer.METHOD).first().orElseThrow().parser());

        ParserLayers withoutMethod = ParserLayers.of(ParserLayer.CLASS, List.of(
                new LayeredParser(ParserLayer.MANAGER, MANAGER_PARSER),
                new LayeredParser(ParserLayer.CLASS, CLASS_PARSER)
        ));
        assertSame(CLASS_PARSER, withoutMethod.first().orElseThrow().parser());
    }

    @Test
    void firstByLayer() {
        ParserLayers layers = all(ParserLayer.METHOD);

        assertSame(CLASS_PARSER, layers.first(ParserLayer.CLASS).orElseThrow().parser());
        assertSame(MANAGER_PARSER, layers.first(ParserLayer.MANAGER).orElseThrow().parser());

        ParserLayers onlyManager = ParserLayers.of(ParserLayer.CLASS, List.of(new LayeredParser(ParserLayer.MANAGER, MANAGER_PARSER)));
        assertEquals(Optional.empty(), onlyManager.first(ParserLayer.CLASS));
    }

    @Test
    void currentIsTheLayerBeingBuilt() {
        assertSame(CLASS_PARSER, all(ParserLayer.CLASS).current().orElseThrow().parser());

        ParserLayers noSibling = ParserLayers.of(ParserLayer.CLASS, List.of(new LayeredParser(ParserLayer.MANAGER, MANAGER_PARSER)));
        assertEquals(Optional.empty(), noSibling.current());
    }

    @Test
    void outerIsOnlyWiderLayers() {
        assertEquals(
                List.of(ParserLayer.CLASS, ParserLayer.MANAGER),
                all(ParserLayer.METHOD).outer().map(LayeredParser::layer).toList()
        );

        assertEquals(
                List.of(ParserLayer.MANAGER),
                all(ParserLayer.CLASS).outer().map(LayeredParser::layer).toList()
        );

        assertEquals(0, all(ParserLayer.MANAGER).outer().count());
    }

    @Test
    void emptyLayers() {
        ParserLayers empty = ParserLayers.of(ParserLayer.CLASS, List.of());

        assertTrue(empty.isEmpty());
        assertTrue(empty.first().isEmpty());
        assertTrue(empty.current().isEmpty());
        assertEquals(0, empty.outer().count());
        assertFalse(all(ParserLayer.CLASS).isEmpty());
    }

}
