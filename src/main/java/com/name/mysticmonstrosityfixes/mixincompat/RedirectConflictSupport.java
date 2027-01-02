package com.name.mysticmonstrosityfixes.mixincompat;

import com.name.mysticmonstrosityfixes.mixin.MixinConfigAccess;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodNode;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;

/**
 * Shared helpers for compatibility bridges that move competing redirects out of other mods' mixins
 * into this mod's combined bridge. It only detaches the matching redirect annotations; the rest of
 * the other mod's mixin stays in place.
 */
public final class RedirectConflictSupport {
    private static final String REDIRECT = "Lorg/spongepowered/asm/mixin/injection/Redirect;";
    private static final Map<String, ClassNode> CLASS_CACHE = new ConcurrentHashMap<>();
    private static volatile ClassLoader resourceLoader;

    private RedirectConflictSupport() {
    }

    public static void setResourceLoader(ClassLoader loader) {
        if (loader != null) {
            resourceLoader = loader;
        }
    }

    public static ClassLoader resourceLoader() {
        ClassLoader captured = resourceLoader;
        if (captured != null) {
            return captured;
        }
        ClassLoader context = Thread.currentThread().getContextClassLoader();
        return context != null ? context : RedirectConflictSupport.class.getClassLoader();
    }

    public static boolean isClassPresent(String className) {
        ClassLoader loader = resourceLoader();
        return loader != null && loader.getResource(className.replace('.', '/') + ".class") != null;
    }

    public static ClassNode readClass(String className) {
        if (className == null) {
            return null;
        }
        ClassNode cached = CLASS_CACHE.get(className);
        if (cached != null) {
            return cached;
        }
        ClassLoader loader = resourceLoader();
        if (loader == null) {
            return null;
        }
        try (InputStream stream = loader.getResourceAsStream(className.replace('.', '/') + ".class")) {
            if (stream == null) {
                return null;
            }
            ClassNode node = new ClassNode();
            new ClassReader(stream).accept(node, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
            CLASS_CACHE.put(className, node);
            return node;
        } catch (IOException | RuntimeException exception) {
            return null;
        }
    }

    public static boolean hasRedirect(ClassNode node, Predicate<RedirectCall> matcher) {
        if (node == null) {
            return false;
        }
        for (MethodNode method : node.methods) {
            for (AnnotationNode redirect : redirectAnnotations(method)) {
                RedirectCall call = call(redirect);
                if (call != null && matcher.test(call)) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Removes only redirect annotations that match the supplied predicate. Returns true when at
     * least one annotation was removed.
     */
    public static boolean removeRedirects(Object mixinInfo, Predicate<RedirectCall> matcher) {
        return removeMatching(MixinConfigAccess.classNode(mixinInfo), matcher);
    }

    private static boolean removeMatching(ClassNode node, Predicate<RedirectCall> matcher) {
        if (node == null) {
            return false;
        }
        boolean removed = false;
        for (MethodNode method : node.methods) {
            List<AnnotationNode> matches = new ArrayList<>();
            for (AnnotationNode redirect : redirectAnnotations(method)) {
                RedirectCall call = call(redirect);
                if (call != null && matcher.test(call)) {
                    matches.add(redirect);
                }
            }
            for (AnnotationNode redirect : matches) {
                removed |= removeAnnotation(method, redirect);
            }
        }
        return removed;
    }

    /**
     * Finds the mixin class for one partner of a known redirect clash. The known class name is
     * tried first so the common case touches a single class resource; a known mixin config is only
     * consulted when the class was renamed.
     */
    public static String findMixinName(
            String fallbackClassName, String configName, Predicate<RedirectCall> matcher
    ) {
        if (hasRedirect(readClass(fallbackClassName), matcher)) {
            return fallbackClassName;
        }
        if (configName == null) {
            return null;
        }
        for (String name : MixinConfigAccess.mixinClassNames(configName)) {
            if (name.equals(fallbackClassName)) {
                continue;
            }
            if (hasRedirect(readClass(name), matcher)) {
                return name;
            }
        }
        return null;
    }

    public static boolean methodMatches(RedirectCall call, String methodName) {
        for (String selector : call.methods()) {
            String trimmed = selector.trim();
            if (trimmed.equals(methodName) || trimmed.startsWith(methodName + "(")) {
                return true;
            }
        }
        return false;
    }

    public static boolean targetsContain(RedirectCall call, String fragment) {
        for (String target : call.targets()) {
            if (target.contains(fragment)) {
                return true;
            }
        }
        return false;
    }

    private static RedirectCall call(AnnotationNode redirect) {
        List<String> methods = strings(annotationValue(redirect, "method"));
        List<String> targets = new ArrayList<>();
        for (AnnotationNode at : atNodes(redirect)) {
            String target = string(annotationValue(at, "target"), "");
            if (!target.isEmpty()) {
                targets.add(target);
            }
        }
        if (methods.isEmpty() && targets.isEmpty()) {
            return null;
        }
        return new RedirectCall(List.copyOf(methods), List.copyOf(targets));
    }

    private static List<AnnotationNode> redirectAnnotations(MethodNode method) {
        List<AnnotationNode> found = new ArrayList<>();
        collect(method.visibleAnnotations, found);
        collect(method.invisibleAnnotations, found);
        return found;
    }

    private static void collect(List<AnnotationNode> source, List<AnnotationNode> target) {
        if (source == null) {
            return;
        }
        for (AnnotationNode annotation : source) {
            if (REDIRECT.equals(annotation.desc)) {
                target.add(annotation);
            }
        }
    }

    private static boolean removeAnnotation(MethodNode method, AnnotationNode annotation) {
        boolean removed = remove(method.visibleAnnotations, annotation);
        removed |= remove(method.invisibleAnnotations, annotation);
        return removed;
    }

    private static boolean remove(List<AnnotationNode> annotations, AnnotationNode annotation) {
        return annotations != null && annotations.removeIf(candidate -> candidate == annotation);
    }

    private static List<AnnotationNode> atNodes(AnnotationNode annotation) {
        Object value = annotationValue(annotation, "at");
        if (value instanceof AnnotationNode node) {
            return List.of(node);
        }
        if (value instanceof List<?> list) {
            List<AnnotationNode> nodes = new ArrayList<>();
            for (Object element : list) {
                if (element instanceof AnnotationNode node) {
                    nodes.add(node);
                }
            }
            return nodes;
        }
        return Collections.emptyList();
    }

    private static Object annotationValue(AnnotationNode annotation, String key) {
        if (annotation != null && annotation.values != null) {
            for (int i = 0; i + 1 < annotation.values.size(); i += 2) {
                if (key.equals(annotation.values.get(i))) {
                    return annotation.values.get(i + 1);
                }
            }
        }
        return null;
    }

    private static List<String> strings(Object value) {
        if (value instanceof String string) {
            return List.of(string);
        }
        if (value instanceof List<?> list) {
            List<String> strings = new ArrayList<>();
            for (Object element : list) {
                if (element instanceof String string) {
                    strings.add(string);
                }
            }
            return strings;
        }
        return Collections.emptyList();
    }

    private static String string(Object value, String fallback) {
        return value instanceof String string ? string : fallback;
    }

    public record RedirectCall(List<String> methods, List<String> targets) {
    }
}
