package com.name.mysticmonstrosityfixes.mixincompat;

import com.mojang.logging.LogUtils;
import com.name.mysticmonstrosityfixes.MysticMixinConfig;
import com.name.mysticmonstrosityfixes.mixin.MixinConfigAccess;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodNode;
import org.slf4j.Logger;

import java.util.List;

/**
 * Lets a {@code @ModifyArg} with an explicit index keep selecting the same argument when another
 * mod's {@code @Redirect} replaces the target invocation. A redirect handler receives the receiver
 * as an extra leading argument, so a previously valid fixed index can point at the receiver or at a
 * different argument after the redirect, and Mixin fails the mixin while transforming the target.
 * <p>
 * When the handler takes one argument and that argument's type appears exactly once in the original
 * call's arguments, and the receiver type cannot also have that type, Mixin can find the argument by
 * type with {@code index = -1} both before and after the redirect. The annotation is only changed
 * when its current index already selects that unique type. Other cases (several arguments of the
 * type, unknown or colliding receiver types, missing descriptors, multi-argument handlers) are left
 * untouched.
 * <p>
 * This runs before Mixin transforms target classes and deliberately references no game or mod
 * classes. The pass walks the prepared mixin class nodes in memory once, so startup cost is the
 * annotation scan rather than class loading.
 */
public final class ModifyArgIndexCompat {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String OPTION = "mixin.fixes.modifyarg_unique_index";
    private static final String MODIFY_ARG = "Lorg/spongepowered/asm/mixin/injection/ModifyArg;";
    private static final String AT = "Lorg/spongepowered/asm/mixin/injection/At;";
    private static final String INVOKE = "INVOKE";
    private static final int AUTO_INDEX = -1;

    private static boolean installed;

    private ModifyArgIndexCompat() {
    }

    public static synchronized boolean installIfEnabled() {
        if (installed) {
            return false;
        }
        if (!MysticMixinConfig.isEnabled(OPTION)) {
            return false;
        }
        int changedAnnotations = 0;
        try {
            for (Object info : MixinConfigAccess.allMixins()) {
                try {
                    ClassNode node = MixinConfigAccess.classNode(info);
                    if (node != null) {
                        changedAnnotations += adjust(node);
                    }
                } catch (Throwable throwable) {
                    if (LOGGER.isDebugEnabled()) {
                        LOGGER.debug("Skipped a prepared mixin while checking @ModifyArg fixed indexes", throwable);
                    }
                }
            }
            installed = true;
        } catch (Throwable throwable) {
            LOGGER.warn("Could not scan prepared mixins for @ModifyArg fixed indexes; leaving them unchanged", throwable);
        }
        return changedAnnotations > 0;
    }

    private static int adjust(ClassNode node) {
        int changes = 0;
        for (MethodNode method : node.methods) {
            if (method.visibleAnnotations == null && method.invisibleAnnotations == null) {
                continue;
            }
            Type modified = null;
            boolean resolved = false;
            for (int pass = 0; pass < 2; pass++) {
                List<AnnotationNode> annotations = pass == 0 ? method.visibleAnnotations : method.invisibleAnnotations;
                if (annotations == null) {
                    continue;
                }
                for (AnnotationNode annotation : annotations) {
                    if (!MODIFY_ARG.equals(annotation.desc)) {
                        continue;
                    }
                    if (!resolved) {
                        modified = singleArgumentType(method);
                        resolved = true;
                    }
                    if (modified != null && adjust(node, method, annotation, modified)) {
                        changes++;
                    }
                }
            }
        }
        return changes;
    }

    private static Type singleArgumentType(MethodNode method) {
        try {
            Type type = Type.getMethodType(method.desc);
            Type[] arguments = type.getArgumentTypes();
            if (arguments.length != 1) {
                return null;
            }
            return arguments[0].equals(type.getReturnType()) ? arguments[0] : null;
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    private static boolean adjust(ClassNode node, MethodNode method, AnnotationNode annotation, Type modified) {
        Object indexValue = annotationValue(annotation, "index");
        if (!(indexValue instanceof Integer index) || index < 0) {
            return false;
        }
        AnnotationNode at = singleAt(annotationValue(annotation, "at"));
        if (at == null || !AT.equals(at.desc)) {
            return false;
        }
        Object kind = annotationValue(at, "value");
        if (kind != null && !(kind instanceof String string && INVOKE.equals(string))) {
            return false;
        }
        Object targetValue = annotationValue(at, "target");
        if (!(targetValue instanceof String target)) {
            return false;
        }
        TargetInfo info = parseTarget(target);
        if (info == null || index >= info.arguments.length) {
            return false;
        }
        if (!modified.equals(info.arguments[index])) {
            return false;
        }
        if ((modified.getSort() == Type.OBJECT || modified.getSort() == Type.ARRAY)
                && info.owner.equals(modified.getInternalName())) {
            return false;
        }
        int matches = 0;
        for (Type argument : info.arguments) {
            if (modified.equals(argument)) {
                matches++;
                if (matches > 1) {
                    return false;
                }
            }
        }
        if (matches != 1 || !useAutoIndex(annotation)) {
            return false;
        }
        if (LOGGER.isDebugEnabled()) {
            LOGGER.debug("{}#{}: @ModifyArg index {} now selects the unique {} argument for target {}",
                    node.name.replace('/', '.'), method.name, index, modified.getClassName(), target);
        }
        return true;
    }

    private static TargetInfo parseTarget(String target) {
        if (target.isEmpty() || target.indexOf(' ') >= 0 || target.indexOf('\t') >= 0 || target.indexOf("->") >= 0) {
            return null;
        }
        int paren = target.indexOf('(');
        if (paren <= 0) {
            return null;
        }
        String prefix = target.substring(0, paren);
        int lastDot = prefix.lastIndexOf('.');
        int semicolon = prefix.indexOf(';');
        String owner;
        if (lastDot > -1) {
            owner = prefix.substring(0, lastDot).replace('.', '/');
        } else if (semicolon > -1 && prefix.startsWith("L")) {
            owner = prefix.substring(1, semicolon).replace('.', '/');
        } else {
            return null;
        }
        if (owner.isEmpty()) {
            return null;
        }
        try {
            Type[] arguments = Type.getMethodType(target.substring(paren)).getArgumentTypes();
            return new TargetInfo(owner, arguments);
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    private static AnnotationNode singleAt(Object value) {
        if (value instanceof AnnotationNode node) {
            return node;
        }
        if (value instanceof List<?> list && list.size() == 1 && list.get(0) instanceof AnnotationNode node) {
            return node;
        }
        return null;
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

    private static boolean useAutoIndex(AnnotationNode annotation) {
        if (annotation.values == null) {
            return false;
        }
        for (int i = 0; i + 1 < annotation.values.size(); i += 2) {
            if ("index".equals(annotation.values.get(i))) {
                annotation.values.set(i + 1, AUTO_INDEX);
                return true;
            }
        }
        return false;
    }

    private record TargetInfo(String owner, Type[] arguments) {
    }
}
