package net.apartium.cocoabeans.commands.parsers;

import net.apartium.cocoabeans.Dispensers;
import net.apartium.cocoabeans.commands.GenericNode;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.Method;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.time.Instant;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * @hidden
 */
@ApiStatus.Internal
public class SourceParserFactory implements ParserFactory {

    @Override
    public @NotNull Collection<ParserResult> getArgumentParser(ParserSite site, ParserScan scan) {
        if (!(site.annotation() instanceof SourceParser sourceParser))
            return Collections.emptyList();

        if (!(site.element() instanceof Method method))
            return Collections.emptyList();

        Type type = method.getGenericReturnType();
        if (!(type instanceof ParameterizedType parameterizedType)
                || !Map.class.equals(parameterizedType.getRawType())
                || parameterizedType.getActualTypeArguments().length != 2
                || !String.class.equals(parameterizedType.getActualTypeArguments()[0])
                || !sourceParser.clazz().equals(parameterizedType.getActualTypeArguments()[1])
        ) {
            throw new IllegalArgumentException("""
                    Invalid return type for %s#%s
                     Expected:  Map<String, %s>
                     Actual:    %s
                    """.formatted(
                    method.getDeclaringClass().getName(),
                    method.getName(),
                    sourceParser.clazz().getSimpleName(),
                    type
            ));
        }

        try {
            return List.of(new ParserResult(new SourceParserImpl<>(
                    scan.node(),
                    sourceParser.keyword(),
                    sourceParser.clazz(),
                    sourceParser.priority(),
                    MethodHandles.publicLookup().unreflect(method),
                    sourceParser.resultMaxAgeInMills(),
                    sourceParser.ignoreCase(),
                    sourceParser.lax()
            ), Scope.CLASS));
        } catch (IllegalAccessException e) {
            Dispensers.dispense(e);
            return Collections.emptyList();
        }
    }

    private static class SourceParserImpl<T> extends MapBasedParser<T> {

        private final GenericNode node;

        private final MethodHandle handle;
        private final long resultMaxAgeInMills;

        private Instant nextCall = Instant.now();
        private Map<String, T> result = null;

        public SourceParserImpl(GenericNode node, String keyword, Class<T> clazz, int priority, MethodHandle handle, long resultMaxAgeInMills, boolean ignoreCase, boolean lax) {
            super(keyword, clazz, priority, ignoreCase, lax);

            this.node = node;

            this.handle = handle;
            this.resultMaxAgeInMills = resultMaxAgeInMills;
        }

        @Override
        public Map<String, T> getMap() {
            if (this.resultMaxAgeInMills == 0)
                return getResult();

            if (this.result == null)
                this.result = getResult();

            if (this.resultMaxAgeInMills == -1)
                return this.result;

            if (Instant.now().isAfter(this.nextCall)) {
                this.nextCall = Instant.now().plusMillis(this.resultMaxAgeInMills);
                this.result = getResult();
            }

            return this.result;
        }

        private Map<String, T> getResult() {
            try {
                return (Map<String, T>) handle.invoke(node);
            } catch (Throwable e) {
                throw new RuntimeException(e);
            }
        }
    }
}
