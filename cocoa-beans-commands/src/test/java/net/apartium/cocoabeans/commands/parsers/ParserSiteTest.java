package net.apartium.cocoabeans.commands.parsers;

import net.apartium.cocoabeans.commands.GenericNode;
import org.junit.jupiter.api.Test;

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.*;

class ParserSiteTest {


    @Retention(RetentionPolicy.RUNTIME)
    private @interface TestAnnotation {}

    @TestAnnotation
    @SuppressWarnings("unused")
    static class Holder implements GenericNode {
        static final String STATIC_FIELD = "static";
        private final String instanceField = "instance";
        String nullField = null;

        public String noParams() { return "method"; }
        private static String privateStatic() { return "private static"; }
        public String withParams(String value) { return value; }
        public String throwing() { throw new IllegalStateException("boom"); }
    }

    private static ParserSite site(String field) throws NoSuchFieldException {
        Field f = Holder.class.getDeclaredField(field);
        return new ParserSite(f, f.getAnnotations().length == 0 ? Holder.class.getAnnotations()[0] : f.getAnnotations()[0]);
    }

    private static ParserSite method(String name, Class<?>... params) throws NoSuchMethodException {
        Method m = Holder.class.getDeclaredMethod(name, params);
        return new ParserSite(m, Holder.class.getAnnotations()[0]);
    }

    @Test
    void readsStaticFieldWithoutAnInstance() throws Exception {
        assertEquals("static", site("STATIC_FIELD").read(null));
    }

    @Test
    void readsPrivateInstanceFieldFromTheNode() throws Exception {
        assertEquals("instance", site("instanceField").read(new Holder()));
        assertNull(site("nullField").read(new Holder()));
    }

    @Test
    void readsMethods() throws Exception {
        assertEquals("method", method("noParams").read(new Holder()));
        assertEquals("private static", method("privateStatic").read(null));
    }

    @Test
    void methodWithParametersIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> method("withParams", String.class).read(new Holder()));
    }

    @Test
    void invocationFailureIsDispensedAsRuntimeException() {
        // same as before the refactor: Dispensers wraps the checked reflective exception
        RuntimeException e = assertThrows(RuntimeException.class, () -> method("throwing").read(new Holder()));

        assertInstanceOf(InvocationTargetException.class, e.getCause());
        assertInstanceOf(IllegalStateException.class, e.getCause().getCause());
    }

    @Test
    void classesCantBeRead() {
        ParserSite site = new ParserSite(Holder.class, Holder.class.getAnnotations()[0]);

        assertThrows(UnsupportedOperationException.class, () -> site.read(null));
    }

    @Test
    void declaringClass() throws Exception {
        assertSame(Holder.class, site("STATIC_FIELD").declaringClass());
        assertSame(Holder.class, method("noParams").declaringClass());
        assertSame(Holder.class, new ParserSite(Holder.class, Holder.class.getAnnotations()[0]).declaringClass());
    }

    @Test
    void withAnnotationKeepsTheElement() throws Exception {
        ParserSite site = site("STATIC_FIELD");
        java.lang.annotation.Annotation other = ParserSiteTest.class.getDeclaredMethods()[0].getAnnotations().length > 0
                ? ParserSiteTest.class.getDeclaredMethods()[0].getAnnotations()[0]
                : Holder.class.getAnnotations()[0];

        ParserSite changed = site.withAnnotation(other);

        assertSame(site.element(), changed.element());
        assertSame(other, changed.annotation());
    }

}
