package net.apartium.cocoabeans.commands.parsers;

import net.apartium.cocoabeans.commands.ParserScanImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static net.apartium.cocoabeans.commands.ParserScanImpl.layer;
import static net.apartium.cocoabeans.commands.ParserScanImpl.layers;
import static org.junit.jupiter.api.Assertions.*;

class ParserScanLayersTest {

    private final Map<String, ArgumentParser<?>> methodParsers = new HashMap<>();
    private final Map<String, ArgumentParser<?>> classParsers = new HashMap<>();
    private final Map<String, ArgumentParser<?>> managerParsers = new HashMap<>();

    private ParserScan context;

    @BeforeEach
    void setUp() {
        context = new ParserScanImpl(
                null,
                ParserLayer.CLASS,
                layers(
                        layer(ParserLayer.CLASS, classParsers),
                        layer(ParserLayer.MANAGER, managerParsers)
                )
        );
    }

    @Test
    void registeredParserIsVisibleRightAway() {
        IntParser parser = new IntParser(0, "x");
        assertTrue(context.getParsers("x").isEmpty());

        context.register(parser);

        assertSame(parser, context.getParsers("x").current().orElseThrow().parser());
        assertSame(parser, classParsers.get("x"));
    }

    @Test
    void registerOnlyTouchesTheCurrentLayer() {
        managerParsers.put("x", new IntParser(0, "x"));

        context.register(new IntParser(1, "x"));

        assertEquals(0, managerParsers.get("x").getPriority());
        assertEquals(1, classParsers.get("x").getPriority());
    }

    @Test
    void lastRegistrationWins() {
        IntParser second = new IntParser(2, "x");

        context.register(new IntParser(1, "x"));
        context.register(second);

        assertSame(second, classParsers.get("x"));
    }

    @Test
    void narrowestLayerWinsLookup() {
        IntParser manager = new IntParser(0, "x");
        IntParser clazz = new IntParser(1, "x");
        managerParsers.put("x", manager);

        assertSame(manager, context.getParserByKeyword("x"));

        context.register(clazz);

        assertSame(clazz, context.getParserByKeyword("x"));
        assertSame(manager, context.getParsers("x").outer().findFirst().orElseThrow().parser());
    }

    @Test
    void unknownKeyword() {
        assertNull(context.getParserByKeyword("nope"));
        assertTrue(context.getParsers("nope").isEmpty());
    }

    @Test
    void methodScanSeesClassAndManager() {
        classParsers.put("c", new IntParser(0, "c"));
        managerParsers.put("m", new IntParser(0, "m"));

        ParserScan methodContext = new ParserScanImpl(
                null,
                ParserLayer.METHOD,
                layers(
                        layer(ParserLayer.METHOD, methodParsers),
                        layer(ParserLayer.CLASS, classParsers),
                        layer(ParserLayer.MANAGER, managerParsers)
                )
        );

        assertEquals(ParserLayer.METHOD, methodContext.currentLayer());
        assertTrue(methodContext.getParsers("c").current().isEmpty());
        assertEquals(ParserLayer.CLASS, methodContext.getParsers("c").first().orElseThrow().layer());
        assertEquals(ParserLayer.MANAGER, methodContext.getParsers("m").first().orElseThrow().layer());

        methodContext.register(new IntParser(0, "c"));
        assertEquals(ParserLayer.METHOD, methodContext.getParsers("c").first().orElseThrow().layer());
    }

    @Test
    void currentLayerMustHaveAMap() {
        assertThrows(IllegalArgumentException.class, () -> new ParserScanImpl(
                null,
                ParserLayer.METHOD,
                layers(layer(ParserLayer.CLASS, classParsers))
        ));
    }

}
