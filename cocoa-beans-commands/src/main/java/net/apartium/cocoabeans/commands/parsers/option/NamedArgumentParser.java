package net.apartium.cocoabeans.commands.parsers.option;

import net.apartium.cocoabeans.commands.CommandProcessingContext;
import net.apartium.cocoabeans.commands.IndexedCommandProcessingContext;
import net.apartium.cocoabeans.commands.exception.BadCommandResponse;
import net.apartium.cocoabeans.commands.option.*;
import net.apartium.cocoabeans.commands.parsers.ArgumentParser;
import net.apartium.cocoabeans.commands.parsers.EmptyInputCapableParser;
import net.apartium.cocoabeans.commands.parsers.IncludableParser;
import net.apartium.cocoabeans.commands.parsers.ResolutionContext;
import net.apartium.cocoabeans.commands.parsers.ResolvableArgumentParser;
import net.apartium.cocoabeans.commands.parsers.UnionCappableParser;
import net.apartium.cocoabeans.commands.parsers.exception.InvalidNamedArgumentResponse;
import net.apartium.cocoabeans.commands.requirements.Requirement;
import net.apartium.cocoabeans.commands.requirements.RequirementEvaluationContext;
import net.apartium.cocoabeans.commands.requirements.RequirementResult;
import org.jetbrains.annotations.ApiStatus;

import java.util.*;

@ApiStatus.AvailableSince("0.0.54")
public class NamedArgumentParser extends ArgumentParser<NamedArgumentResult> implements UnionCappableParser<NamedArgumentResult>, IncludableParser<NamedArgument>, EmptyInputCapableParser, ResolvableArgumentParser<NamedArgumentResult> {

    public static final String DEFAULT_KEYWORD = "named-argument";
    public static final int DEFAULT_PRIORITY = 0;

    private final Set<NamedArgument> namedArguments;
    private final Map<String, NamedArgument> namedArgumentMap = new HashMap<>();

    private final Map<OptionArgument<?>, ArgumentParser<?>> boundParsers;
    private final boolean resolved;

    public NamedArgumentParser(String keyword, int priority, Collection<NamedArgument> namedArguments) {
        this(keyword, priority, namedArguments, Map.of());
    }

    private NamedArgumentParser(String keyword, int priority, Collection<NamedArgument> namedArguments, Map<OptionArgument<?>, ArgumentParser<?>> boundParsers) {
        super(keyword, NamedArgumentResult.class, priority, true);

        this.boundParsers = Collections.unmodifiableMap(new IdentityHashMap<>(boundParsers));
        this.resolved = namedArguments.stream().noneMatch(this::isUnresolved);

        this.namedArguments = Set.copyOf(namedArguments);

        for (NamedArgument namedArgument : namedArguments) {
            NamedArgument old = namedArgumentMap.put(namedArgument.form().toLowerCase(), namedArgument);
            if (old != null)
                throw new IllegalArgumentException("Named argument '" + namedArgument.form() + "' is already registered");

            for (String form : namedArgument.forms()) {
                old = namedArgumentMap.put(form.toLowerCase(), namedArgument);
                if (old != null)
                    throw new IllegalArgumentException("Named argument '" + form + "' is already registered");
            }
        }

    }

    public NamedArgumentParser(String keyword, int priority) {
        this(keyword, priority, List.of());
    }

    public NamedArgumentParser(String keyword, Collection<NamedArgument> namedArguments) {
        this(keyword, DEFAULT_PRIORITY, namedArguments);
    }

    public NamedArgumentParser(int priority, Collection<NamedArgument> namedArguments) {
        this(DEFAULT_KEYWORD, priority, namedArguments);
    }

    @Override
    public Optional<ParseResult<NamedArgumentResult>> parse(CommandProcessingContext context) {
        try {
            Reader reader = new Reader(context, false);
            reader.read();
            return Optional.of(new ParseResult<>(
                    reader.build(),
                    reader.index
            ));
        } catch (BadFlag badFlag) {
            context.report(
                    this,
                    new InvalidNamedArgumentResponse(
                            new IndexedCommandProcessingContext(context, badFlag.lastIndex),
                            this,
                            badFlag.getMessage(),
                            badFlag.error
                    )
            );
            return Optional.empty();
        }
    }

    @Override
    public OptionalInt tryParse(CommandProcessingContext context) {
        try {
            Reader reader = new Reader(context, true);
            reader.read();
            return OptionalInt.of(reader.index);
        } catch (BadFlag badFlag) {
            context.report(
                    this,
                    new InvalidNamedArgumentResponse(
                            new IndexedCommandProcessingContext(context, badFlag.lastIndex),
                            this,
                            badFlag.getMessage(),
                            badFlag.error
                    )
            );
            return OptionalInt.empty();
        }
    }

    @Override
    public Optional<TabCompletionResult> tabCompletion(CommandProcessingContext processingContext) {
        return Optional.empty();
    }

    @Override
    public Class<NamedArgument> includeType() {
        return NamedArgument.class;
    }

    @Override
    public ArgumentParser<NamedArgumentResult> include(Collection<NamedArgument> values) {
        Set<NamedArgument> arguments = Collections.newSetFromMap(new IdentityHashMap<>());
        arguments.addAll(this.namedArguments);
        arguments.addAll(values);

        return new NamedArgumentParser(getKeyword(), getPriority(), arguments, this.boundParsers);
    }

    @Override
    public boolean isResolved() {
        return resolved;
    }

    @Override
    public ArgumentParser<NamedArgumentResult> resolve(ResolutionContext context) {
        Map<OptionArgument<?>, ArgumentParser<?>> bindings = new IdentityHashMap<>(this.boundParsers);

        for (NamedArgument namedArgument : namedArguments) {
            if (!isUnresolved(namedArgument))
                continue;

            OptionArgument<?> option = (OptionArgument<?>) namedArgument;
            ArgumentParser<?> parser = context.getParserByKeyword(option.parserKeyword());
            if (parser == null)
                throw new IllegalArgumentException("No parser with keyword '" + option.parserKeyword() + "' for named argument '" + option.form() + "'");

            bindings.put(option, parser);
        }

        return new NamedArgumentParser(getKeyword(), getPriority(), namedArguments, bindings);
    }

    private boolean isUnresolved(NamedArgument namedArgument) {
        return namedArgument instanceof OptionArgument<?> option
                && option.parser() == null
                && !boundParsers.containsKey(option);
    }

    @SuppressWarnings("unchecked")
    private <T> ArgumentParser<T> parserOf(OptionArgument<T> option) {
        ArgumentParser<T> parser = option.parser();
        if (parser != null)
            return parser;

        ArgumentParser<?> bound = boundParsers.get(option);
        if (bound == null)
            throw new IllegalStateException("Parser '" + option.parserKeyword() + "' of named argument '" + option.form() + "' was never resolved");

        return (ArgumentParser<T>) bound;
    }

    @Override
    public ArgumentParser<NamedArgumentResult> union(ArgumentParser<?>... parsers) {
        Set<NamedArgument> arguments = Collections.newSetFromMap(new IdentityHashMap<>());
        arguments.addAll(this.namedArguments);
        Map<OptionArgument<?>, ArgumentParser<?>> bindings = new IdentityHashMap<>(this.boundParsers);

        for (ArgumentParser<?> parser : parsers) {
            if (!(parser instanceof NamedArgumentParser namedArgumentParser))
                throw new IllegalArgumentException("Parser " + parser.getClass().getName() + " is not a named argument parser");

            arguments.addAll(namedArgumentParser.namedArguments);

            namedArgumentParser.boundParsers.forEach((option, bound) -> {
                ArgumentParser<?> old = bindings.put(option, bound);
                if (old != null && old != bound)
                    throw new IllegalArgumentException("Named argument '" + option.form() + "' is bound to two different parsers");
            });
        }

        return new NamedArgumentParser(getKeyword(), getPriority(), arguments, bindings);
    }

    private final class Reader {

        private final Set<FlagArgument> flagArguments = Collections.newSetFromMap(new IdentityHashMap<>());
        private final Map<OptionArgument<?>, OptionArgumentValue<?>> optionArguments = new IdentityHashMap<>();
        private final CommandProcessingContext context;
        private final List<String> args;
        private final boolean tryParse;
        private String[] argsAsArray = null;
        private int index;

        public Reader(CommandProcessingContext context, boolean tryParse) {
            this.context = context;
            this.args = context.args();
            this.index = context.index();
            this.tryParse = tryParse;
        }

        private void read() throws BadFlag {
            for (; this.index < args.size(); this.index++) {
                String token = args.get(this.index);
                if (!token.startsWith("-"))
                    return;

                if (token.length() == 1)
                    throw new BadFlag("Invalid usage of named arguments", this.index, null);

                token = token.substring(1);
                boolean doubleDash = token.startsWith("-");
                if (doubleDash)
                    token = token.substring(1);

                if (token.isEmpty())
                    throw new BadFlag("Invalid usage of named arguments", this.index, null);

                index = readArg(token, doubleDash);
            }
        }

        private int readArg(String token, boolean doubleDash) throws BadFlag {
            List<NamedArgument> namedArguments = new ArrayList<>();
            if (doubleDash) {
                namedArguments.add(Optional.ofNullable(namedArgumentMap.getOrDefault(token, null))
                        .orElseThrow(() -> new BadFlag("There is no --" + token + " named argument", index, null)));
            } else {
                for (char c : token.toCharArray()) {
                    NamedArgument namedArgument = Optional.ofNullable(namedArgumentMap.getOrDefault(String.valueOf(c), null))
                            .orElseThrow(() -> new BadFlag("There is no -" + c + " named argument", index, null));

                    if (namedArgument instanceof OptionArgument<?> && !namedArguments.isEmpty())
                        throw new BadFlag("Unexpected variation of named arguments", index, null);

                    namedArguments.add(namedArgument);
                }
            }

            for (NamedArgument namedArgument : namedArguments) {
                if (namedArgument instanceof FlagArgument flagArgument) {
                    add(flagArgument, index);
                    continue;
                }

                if (namedArgument instanceof OptionArgument<?> optionArgument)
                    return readOption(optionArgument) - 1;

                throw new BadFlag("Unexpected variation of named arguments", index, null);
            }

            return index;

        }

        private <T> int readOption(OptionArgument<T> optionArgument) throws BadFlag {
            int startIndex = index + 1;
            if (startIndex >= args.size())
                throw new BadFlag("Missing value for " + optionArgument.form(), index, null);

            IndexedCommandProcessingContext processingContext = new IndexedCommandProcessingContext(
                    context,
                    startIndex,
                    true
            );

            if (tryParse) {
                int newIndex = parserOf(optionArgument).tryParse(processingContext)
                        .orElseThrow(() -> orElseThrowParseFailure(processingContext, optionArgument));

                add(optionArgument, newIndex, new OptionArgumentValue<>(optionArgument, null, "-tryParse-"), false);
                return newIndex;
            }

            ParseResult<T> parseResult = parserOf(optionArgument).parse(processingContext)
                    .orElseThrow(() -> orElseThrowParseFailure(processingContext, optionArgument));

            T result = parseResult.result();
            int newIndex = parseResult.newIndex();

            add(
                    optionArgument,
                    newIndex,
                    new OptionArgumentValue<>(
                            optionArgument,
                            result,
                            String.join(" ", args.subList(index, newIndex))
                    )
            );
            return newIndex;
        }

        private BadFlag orElseThrowParseFailure(IndexedCommandProcessingContext processingContext, OptionArgument<?> optionArgument) {
            BadCommandResponse badCommandResponse = Optional.ofNullable(processingContext.errors())
                    .flatMap(m -> m.values()
                            .stream()
                            .findFirst()
                    )
                    .orElse(null);

            if (badCommandResponse == null)
                return new BadFlag("Missing value for " + optionArgument.form(), index, null);

            return new BadFlag(badCommandResponse.getMessage(), index, badCommandResponse);
        }

        private void add(FlagArgument argument, int index) throws BadFlag {
            requireNew(argument, index);
            meetRequirement(argument);

            flagArguments.add(argument);
        }

        private <T> void add(OptionArgument<T> argument, int index, OptionArgumentValue<T> value) {
            add(argument, index, value, true);
        }

        private <T> void add(OptionArgument<T> argument, int index, OptionArgumentValue<T> value, boolean validateValue) {
            requireNew(argument, index);
            if (validateValue)
                ensuresValidation(argument, index, value.orNull());

            meetRequirement(argument);

            optionArguments.put(argument, value);
        }

        private <T> void ensuresValidation(OptionArgument<T> argument, int index, T value) {
            BadCommandResponse badCommandResponse = argument.validate(value).orElse(null);
            if (badCommandResponse != null)
                throw new BadFlag(badCommandResponse.getMessage(), index, badCommandResponse);
        }

        private void requireNew(NamedArgument argument, int index) {
            if (has(argument))
                throw new BadFlag(argument.form() + " was given twice.", index, null);
        }

        private void meetRequirement(NamedArgument argument) {
            Requirement requirement = argument.requirement();
            if (requirement == null)
                return;

            if (argsAsArray == null)
                argsAsArray = args.toArray(new String[0]);

            RequirementResult requirementResult = requirement.meetsRequirement(new RequirementEvaluationContext(
                    context.sender(),
                    context.label(),
                    argsAsArray,
                    index
            ));

            if (requirementResult.hasError())
                throw new BadFlag(requirementResult.getError().getMessage(), index, requirementResult.getError());
        }

        public boolean has(NamedArgument argument) {
            if (argument instanceof FlagArgument flagArgument)
                return flagArguments.contains(flagArgument);
            else if (argument instanceof OptionArgument<?> optionArgument)
                return optionArguments.containsKey(optionArgument);
            else return false;
        }

        private NamedArgumentResult build() {
            return new NamedArgumentResult(
                    flagArguments,
                    optionArguments
            );
        }
    }

    private static final class BadFlag extends RuntimeException {

        private final int lastIndex;
        private final BadCommandResponse error;

        BadFlag(String message, int lastIndex, BadCommandResponse error) {
            super(message, null, false, false);

            this.lastIndex = lastIndex;
            this.error = error;
        }

    }

}
