package ch.lazymaple.f4j.repo.docs;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.function.UnaryOperator;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaFileObject;
import javax.tools.SimpleJavaFileObject;
import javax.tools.ToolProvider;

import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * The Java examples that the users of the library copy from its guides and its Javadoc.
 *
 * <p>An example can use the types and the variables of {@code Examples.java.txt} without declaring them. A block holds
 * declarations when a line starts, not indented, with an annotation, a modifier, a type or a method; otherwise the
 * method signatures of an interface, or statements. In the Javadoc the examples are the {@code <pre>} blocks that hold a {@code @code} tag.
 */
class DocumentationExamplesTest {

    @TempDir
    private static Path classes;

    @ParameterizedTest
    @MethodSource({"guideExamples", "javadocExamples"})
    void javaBlock_shouldCompile(JavaBlock javaBlock) {
        final List<String> errors = javaBlock.compilationErrors(classes);

        assertThat(errors).isEmpty();
    }

    private static Stream<JavaBlock> guideExamples() {
        return Stream.concat(files(Path.of(""), 1), files(Path.of("docs"), Integer.MAX_VALUE))
                .filter(path -> path.toString().endsWith(".md") && !path.startsWith("docs/release-notes"))
                .flatMap(JavaBlock::ofGuide);
    }

    private static Stream<JavaBlock> javadocExamples() {
        return files(Path.of("src/main/java"), Integer.MAX_VALUE)
                .filter(path -> path.toString().endsWith(".java"))
                .flatMap(JavaBlock::ofJavadoc);
    }

    private static Stream<Path> files(Path directory, int depth) {
        try (Stream<Path> paths = Files.walk(directory.toAbsolutePath(), depth)) {
            final Path root = Path.of("").toAbsolutePath();
            return paths.filter(Files::isRegularFile).map(root::relativize).sorted().toList().stream();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private record JavaBlock(Path document, long line, String code) {

        private static final Pattern GUIDE_BLOCK =
                Pattern.compile("^```java\\n(.*?)^```$", Pattern.MULTILINE | Pattern.DOTALL);

        private static final Pattern JAVADOC_BLOCK = Pattern.compile(
                "<pre>\\{@code(?: |\\n)(.*?)(?:^[ \\t]*\\* ?)?\\}</pre>", Pattern.MULTILINE | Pattern.DOTALL);

        private static final Pattern JAVADOC_MARGIN = Pattern.compile("^[ \\t]*\\* ?", Pattern.MULTILINE);

        static Stream<JavaBlock> ofGuide(Path document) {
            return of(document, GUIDE_BLOCK, UnaryOperator.identity());
        }

        static Stream<JavaBlock> ofJavadoc(Path source) {
            return of(
                    source,
                    JAVADOC_BLOCK,
                    comment -> JAVADOC_MARGIN.matcher(comment).replaceAll(""));
        }

        private static Stream<JavaBlock> of(Path document, Pattern javaBlock, UnaryOperator<String> toCode) {
            final String text = read(document);
            return javaBlock
                    .matcher(text)
                    .results()
                    .map(block -> new JavaBlock(
                            document,
                            text.substring(0, block.start(1)).lines().count() + 1,
                            toCode.apply(block.group(1))));
        }

        private static String read(Path path) {
            try {
                return Files.readString(path);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }

        List<String> compilationErrors(Path classes) {
            final String imports =
                    code.lines().filter(line -> line.startsWith("import ")).collect(Collectors.joining(" "));
            final String body = code.replaceAll("(?m)^import .*$", "");
            final Wrapper wrapper = Wrapper.of(body);
            final String beforeTheCode =
                    read(Path.of("src/test/resources/docs/Examples.java.txt")).replace("/* imports */", imports)
                            + wrapper.before;
            final JavaSource source = new JavaSource(beforeTheCode + body + wrapper.after);
            final DiagnosticCollector<JavaFileObject> diagnostics = new DiagnosticCollector<>();

            ToolProvider.getSystemJavaCompiler()
                    .getTask(
                            null,
                            null,
                            diagnostics,
                            List.of("-proc:none", "-d", classes.toString()),
                            null,
                            List.of(source))
                    .call();

            final long linesBeforeTheCode = beforeTheCode.lines().count();
            return diagnostics.getDiagnostics().stream()
                    .filter(diagnostic -> diagnostic.getKind() == Diagnostic.Kind.ERROR)
                    .map(diagnostic -> "%s:%d %s"
                            .formatted(
                                    document,
                                    line + diagnostic.getLineNumber() - linesBeforeTheCode - 1,
                                    diagnostic.getMessage(Locale.ENGLISH)))
                    .toList();
        }

        @Override
        public String toString() {
            return document + ":" + line;
        }
    }

    private enum Wrapper {
        SIGNATURES("interface Signatures {\n", "}}"),
        DECLARATIONS("", "}"),
        STATEMENTS("void examples() throws Exception {\n", "}}");

        private static final Pattern SIGNATURE =
                Pattern.compile("^[A-Za-z][\\w<>, ]* \\w+\\([^)=]*\\);", Pattern.MULTILINE);

        private static final Pattern DECLARATION = Pattern.compile(
                "^(@|public |private |class |interface |record |[A-Z][\\w<>, ]* \\w+\\([^)=]*\\) *\\{)",
                Pattern.MULTILINE);

        private final String before;
        private final String after;

        Wrapper(String before, String after) {
            this.before = before;
            this.after = after;
        }

        static Wrapper of(String code) {
            if (DECLARATION.matcher(code).find()) {
                return DECLARATIONS;
            }
            return SIGNATURE.matcher(code).find() ? SIGNATURES : STATEMENTS;
        }
    }

    private static final class JavaSource extends SimpleJavaFileObject {

        private final String code;

        private JavaSource(String code) {
            super(URI.create("string:///Examples.java"), Kind.SOURCE);
            this.code = code;
        }

        @Override
        public CharSequence getCharContent(boolean ignoreEncodingErrors) {
            return code;
        }
    }
}
