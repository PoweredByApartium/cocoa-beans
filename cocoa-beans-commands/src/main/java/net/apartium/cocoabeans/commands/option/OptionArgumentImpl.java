package net.apartium.cocoabeans.commands.option;

import net.apartium.cocoabeans.Ensures;
import net.apartium.cocoabeans.commands.exception.BadCommandResponse;
import net.apartium.cocoabeans.commands.parsers.ArgumentParser;
import net.apartium.cocoabeans.commands.requirements.Requirement;
import org.jetbrains.annotations.ApiStatus;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * @hidden
 **/
@NullMarked
@ApiStatus.Internal
/* package-private */ record OptionArgumentImpl<T>(
        String form,
        Set<String> forms,
        String usage,
        @Nullable ArgumentParser<T> parser,
        @Nullable String parserKeyword,
        @Nullable Supplier<T> defaultValueSupplier,
        @Nullable Requirement requirement,
        @Nullable Function<T, @Nullable BadCommandResponse> validationFunction
) implements OptionArgument<T> {

    OptionArgumentImpl {
        Ensures.notEmpty(form, "Form cannot be empty");
        Ensures.notEmpty(usage, "Usage cannot be empty");
        if (parser == null)
            Ensures.notEmpty(parserKeyword, "Parser or parser keyword is required");

        forms = Set.copyOf(forms);
    }

    @Override
    public Optional<BadCommandResponse> validate(T value) {
        if (validationFunction == null)
            return Optional.empty();

        return Optional.ofNullable(validationFunction.apply(value));
    }

    @Override
    public boolean hasDefaultValue() {
        return defaultValueSupplier != null;
    }


}
