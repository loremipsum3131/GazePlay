package net.gazeplay.sdk.processor;

import javax.annotation.processing.AbstractProcessor;
import javax.annotation.processing.Filer;
import javax.annotation.processing.Messager;
import javax.annotation.processing.ProcessingEnvironment;
import javax.annotation.processing.RoundEnvironment;
import javax.lang.model.SourceVersion;
import javax.lang.model.element.AnnotationMirror;
import javax.lang.model.element.AnnotationValue;
import javax.lang.model.element.Element;
import javax.lang.model.element.ElementKind;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.Modifier;
import javax.lang.model.element.TypeElement;
import javax.lang.model.type.TypeMirror;
import javax.lang.model.util.ElementFilter;
import javax.lang.model.util.Types;
import javax.tools.Diagnostic;
import javax.tools.FileObject;
import javax.tools.StandardLocation;
import java.io.IOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;

/**
 * Registers every class annotated with {@code net.gazeplay.sdk.GazePlayGame} in
 * {@code META-INF/services/net.gazeplay.sdk.Game}, so that adding a game never requires editing another
 * file, and checks the declaration: {@code public final} class implementing {@code Game}, public
 * no-argument constructor, valid id, id equal to the module name (or starting with it and a dash) when
 * the build passes {@code -Agazeplay.gameId=<module>}, {@code sharesResourcesWith} naming the module's
 * main game (the module name), and at least one menu category, none repeated.
 */
public final class GameProcessor extends AbstractProcessor {

    static final String ANNOTATION = "net.gazeplay.sdk.GazePlayGame";
    static final String GAME = "net.gazeplay.sdk.Game";
    static final String SERVICE_FILE = "META-INF/services/" + GAME;
    /**
     * Games of the module, one per line: {@code <id>} or {@code <id> <sharesResourcesWith>}. Read by the build
     * to check each game's resources.
     */
    static final String IDS_FILE = "META-INF/gazeplay/games.list";
    static final String GAME_ID_OPTION = "gazeplay.gameId";
    private static final Pattern ID_PATTERN = Pattern.compile("[a-z0-9]+(-[a-z0-9]+)*");

    private final Set<String> registered = new TreeSet<>();
    private final Set<String> ids = new TreeSet<>();
    private final Map<String, String> idLines = new java.util.TreeMap<>();
    private Messager messager;
    private Filer filer;
    private Types types;

    @Override
    public synchronized void init(ProcessingEnvironment processingEnv) {
        super.init(processingEnv);
        messager = processingEnv.getMessager();
        filer = processingEnv.getFiler();
        types = processingEnv.getTypeUtils();
    }

    @Override
    public Set<String> getSupportedAnnotationTypes() {
        return Set.of(ANNOTATION);
    }

    @Override
    public Set<String> getSupportedOptions() {
        return Set.of(GAME_ID_OPTION);
    }

    @Override
    public SourceVersion getSupportedSourceVersion() {
        return SourceVersion.latestSupported();
    }

    @Override
    public boolean process(Set<? extends TypeElement> annotations, RoundEnvironment roundEnv) {
        if (roundEnv.processingOver()) {
            writeServiceFile();
            return false;
        }
        TypeElement annotation = processingEnv.getElementUtils().getTypeElement(ANNOTATION);
        TypeElement game = processingEnv.getElementUtils().getTypeElement(GAME);
        if (annotation == null || game == null) {
            return false;
        }
        for (Element element : roundEnv.getElementsAnnotatedWith(annotation)) {
            if (check(element, game)) {
                registered.add(((TypeElement) element).getQualifiedName().toString());
                String id = annotationId((TypeElement) element);
                String shared = annotationString((TypeElement) element, "sharesResourcesWith");
                ids.add(id);
                idLines.put(id, shared == null || shared.isEmpty() ? id : id + " " + shared);
            }
        }
        // Never claim the annotation: other processors may need it too.
        return false;
    }

    private boolean check(Element element, TypeElement game) {
        if (element.getKind() != ElementKind.CLASS) {
            return error(element, "@GazePlayGame can only annotate a class");
        }
        TypeElement type = (TypeElement) element;
        boolean ok = true;
        Set<Modifier> modifiers = type.getModifiers();
        if (!modifiers.contains(Modifier.PUBLIC) || !modifiers.contains(Modifier.FINAL)) {
            ok = error(type, "A game class must be public final");
        }
        if (type.getEnclosingElement().getKind() != ElementKind.PACKAGE) {
            ok = error(type, "A game class must be a top-level class");
        }
        TypeMirror gameType = types.erasure(game.asType());
        if (!types.isAssignable(types.erasure(type.asType()), gameType)) {
            ok = error(type, "A game class must implement " + GAME);
        } else {
            ok &= checkVariants(type, gameType);
        }
        boolean publicNoArgConstructor = ElementFilter.constructorsIn(type.getEnclosedElements()).stream()
            .anyMatch(c -> c.getParameters().isEmpty() && c.getModifiers().contains(Modifier.PUBLIC));
        if (!publicNoArgConstructor) {
            ok = error(type, "A game class needs a public no-argument constructor");
        }
        String id = annotationId(type);
        if (id == null || !ID_PATTERN.matcher(id).matches()) {
            ok = error(type, "Invalid game id \"" + id + "\": use lower-case letters, digits and dashes");
        } else {
            String module = processingEnv.getOptions().get(GAME_ID_OPTION);
            if (module != null && !id.equals(module) && !id.startsWith(module + "-")) {
                ok = error(type, "Game id \"" + id + "\" must be the module directory name \"" + module
                    + "\" or start with \"" + module + "-\"");
            }
            String shared = annotationString(type, "sharesResourcesWith");
            if (shared != null && !shared.isEmpty() && (!id.startsWith(shared + "-")
                || (module != null && !shared.equals(module)))) {
                ok = error(type, "sharesResourcesWith = \"" + shared + "\" must be the module name"
                    + (module == null ? "" : " \"" + module + "\"") + ", which the id \"" + id + "\" extends");
            }
            if (!ids.add(id)) {
                ok = error(type, "Duplicate game id \"" + id + "\"");
            }
            ids.remove(id); // added again by process() once every check has passed
        }
        ok &= checkCategories(type);
        return ok;
    }

    /** {@code category} names at least one category, each once. */
    private boolean checkCategories(TypeElement type) {
        java.util.List<String> categories = annotationList(type, "category");
        if (categories == null) {
            return true; // missing: already reported by the compiler
        }
        if (categories.isEmpty()) {
            return error(type, "@GazePlayGame(category = ...) must name at least one category");
        }
        if (new java.util.HashSet<>(categories).size() != categories.size()) {
            return error(type, "@GazePlayGame(category = " + categories + ") repeats a category");
        }
        return true;
    }

    /** The constants of an array-valued element of the annotation (a single value counts as one), or null. */
    private static java.util.List<String> annotationList(TypeElement type, String name) {
        for (AnnotationMirror mirror : type.getAnnotationMirrors()) {
            if (((TypeElement) mirror.getAnnotationType().asElement()).getQualifiedName().contentEquals(ANNOTATION)) {
                for (Map.Entry<? extends ExecutableElement, ? extends AnnotationValue> entry
                    : mirror.getElementValues().entrySet()) {
                    if (entry.getKey().getSimpleName().contentEquals(name)) {
                        Object value = entry.getValue().getValue();
                        if (value instanceof java.util.List<?> values) {
                            return values.stream().map(v -> String.valueOf(((AnnotationValue) v).getValue())).toList();
                        }
                        return java.util.List.of(String.valueOf(value));
                    }
                }
            }
        }
        return null;
    }

    /** The {@code variants} of the annotation must be the {@code V} of {@code Game<V>}. */
    private boolean checkVariants(TypeElement type, TypeMirror gameType) {
        TypeMirror declared = null;
        for (TypeMirror candidate : type.getInterfaces()) {
            if (types.isSameType(types.erasure(candidate), gameType)
                && candidate instanceof javax.lang.model.type.DeclaredType declaredType
                && declaredType.getTypeArguments().size() == 1) {
                declared = declaredType.getTypeArguments().get(0);
            }
        }
        if (declared == null) {
            return error(type, "A game class must implement " + GAME + "<V> directly, with V its variant enum");
        }
        TypeMirror annotated = annotationVariants(type);
        if (annotated == null) {
            annotated = processingEnv.getElementUtils().getTypeElement("net.gazeplay.sdk.NoVariant").asType();
        }
        if (!types.isSameType(types.erasure(declared), types.erasure(annotated))) {
            return error(type, "@GazePlayGame(variants = " + annotated + ") does not match Game<" + declared + ">");
        }
        return true;
    }

    private static TypeMirror annotationVariants(TypeElement type) {
        for (AnnotationMirror mirror : type.getAnnotationMirrors()) {
            if (((TypeElement) mirror.getAnnotationType().asElement()).getQualifiedName().contentEquals(ANNOTATION)) {
                for (Map.Entry<? extends ExecutableElement, ? extends AnnotationValue> entry
                    : mirror.getElementValues().entrySet()) {
                    if (entry.getKey().getSimpleName().contentEquals("variants")) {
                        return (TypeMirror) entry.getValue().getValue();
                    }
                }
            }
        }
        return null;
    }

    private static String annotationId(TypeElement type) {
        return annotationString(type, "id");
    }

    private static String annotationString(TypeElement type, String name) {
        for (AnnotationMirror mirror : type.getAnnotationMirrors()) {
            if (((TypeElement) mirror.getAnnotationType().asElement()).getQualifiedName().contentEquals(ANNOTATION)) {
                for (Map.Entry<? extends ExecutableElement, ? extends AnnotationValue> entry
                    : mirror.getElementValues().entrySet()) {
                    if (entry.getKey().getSimpleName().contentEquals(name)) {
                        return String.valueOf(entry.getValue().getValue());
                    }
                }
            }
        }
        return null;
    }

    private boolean error(Element element, String message) {
        messager.printMessage(Diagnostic.Kind.ERROR, message, element);
        return false;
    }

    private void writeServiceFile() {
        if (registered.isEmpty()) {
            return;
        }
        write(SERVICE_FILE, registered);
        write(IDS_FILE, new java.util.LinkedHashSet<>(idLines.values()));
    }

    private void write(String path, Set<String> lines) {
        try {
            FileObject file = filer.createResource(StandardLocation.CLASS_OUTPUT, "", path);
            try (Writer writer = new java.io.OutputStreamWriter(file.openOutputStream(), StandardCharsets.UTF_8)) {
                for (String line : lines) {
                    writer.write(line);
                    writer.write('\n');
                }
            }
        } catch (IOException e) {
            messager.printMessage(Diagnostic.Kind.ERROR, "Cannot write " + path + ": " + e.getMessage());
        }
    }
}
