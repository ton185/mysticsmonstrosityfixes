package com.name.mysticmonstrosityfixes.mixincompat;

import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * FastEvents gives a rewritten event post its own holder field, named after the method that
 * contains the post and the site index within that method. That is unique for one class, but
 * FastEvents runs on each Mixin class before Mixin merges the classes into their target. Two
 * Mixin handlers with the same original method name in different Mixin classes therefore
 * generate the same holder field name, and Mixin merges those fields into one. Both handlers
 * then share a holder whose cached event type and listener list belong to whichever handler ran
 * first, so the other handler dispatches its event to the wrong listener list.
 * <p>
 * This helper runs after all Mixin application on a target class and gives every handler that
 * reads a shared FastEvents holder field its own copy of that field. The new field is
 * initialized in the target's static initializer the same way FastEvents initializes its own
 * holders. Classes without a holder shared by multiple methods are left untouched.
 */
public final class FastEventsHolderCollisionSupport {
    private static final String HOLDER_PREFIX = "fastevents$h$";
    private static final String HOLDER_DESC = "Lio/github/nutant/fastevents/FastDispatch$Holder;";
    private static final String HOLDER_HELPER = "io/github/nutant/fastevents/FastDispatch";
    private static final String HOLDER_METHOD = "holder";
    private static final String HOLDER_METHOD_DESC = "()" + HOLDER_DESC;
    private static final String HOLDER_SPLIT_INFIX = "$fix$";

    private FastEventsHolderCollisionSupport() {
    }

    /**
     * Splits every FastEvents holder field that more than one method of the target class reads.
     *
     * @return the number of shared holder fields that were split
     */
    public static int repair(ClassNode targetClass) {
        if (targetClass == null || targetClass.fields == null || targetClass.methods == null) {
            return 0;
        }

        final Map<String, FieldNode> holderFields = new LinkedHashMap<>();
        final Set<String> usedFieldNames = new HashSet<>();
        for (FieldNode field : targetClass.fields) {
            usedFieldNames.add(field.name);
            if (field.name.startsWith(HOLDER_PREFIX) && HOLDER_DESC.equals(field.desc)) {
                holderFields.put(field.name, field);
            }
        }
        if (holderFields.isEmpty()) {
            return 0;
        }

        final Map<String, List<MethodNode>> readers = new LinkedHashMap<>();
        for (MethodNode method : targetClass.methods) {
            if (method.instructions == null || method.instructions.size() == 0) {
                continue;
            }
            final Set<String> referenced = new LinkedHashSet<>();
            for (AbstractInsnNode instruction : method.instructions) {
                if (instruction.getOpcode() != Opcodes.GETSTATIC || !(instruction instanceof FieldInsnNode)) {
                    continue;
                }
                final FieldInsnNode fieldInstruction = (FieldInsnNode) instruction;
                if (!targetClass.name.equals(fieldInstruction.owner)
                        || !HOLDER_DESC.equals(fieldInstruction.desc)
                        || !holderFields.containsKey(fieldInstruction.name)) {
                    continue;
                }
                referenced.add(fieldInstruction.name);
            }
            for (String name : referenced) {
                readers.computeIfAbsent(name, ignored -> new ArrayList<>()).add(method);
            }
        }

        final List<FieldNode> addedFields = new ArrayList<>();
        int splitCount = 0;
        int nextId = 0;
        for (Map.Entry<String, List<MethodNode>> entry : readers.entrySet()) {
            final List<MethodNode> methods = entry.getValue();
            if (methods.size() < 2) {
                continue;
            }
            final FieldNode original = holderFields.get(entry.getKey());
            if (original == null) {
                continue;
            }
            for (int index = 1; index < methods.size(); index++) {
                final MethodNode method = methods.get(index);
                String newName;
                do {
                    newName = entry.getKey() + HOLDER_SPLIT_INFIX + (nextId++);
                } while (!usedFieldNames.add(newName));
                final FieldNode copy = new FieldNode(original.access, newName, HOLDER_DESC, null, null);
                targetClass.fields.add(copy);
                addedFields.add(copy);
                replaceHolderReads(method, targetClass.name, entry.getKey(), newName);
                splitCount++;
            }
        }
        if (addedFields.isEmpty()) {
            return 0;
        }

        addHolderInitialization(targetClass, addedFields);
        return splitCount;
    }

    private static void replaceHolderReads(MethodNode method, String owner, String oldName, String newName) {
        for (AbstractInsnNode instruction : method.instructions) {
            if (instruction.getOpcode() != Opcodes.GETSTATIC || !(instruction instanceof FieldInsnNode)) {
                continue;
            }
            final FieldInsnNode fieldInstruction = (FieldInsnNode) instruction;
            if (owner.equals(fieldInstruction.owner)
                    && oldName.equals(fieldInstruction.name)
                    && HOLDER_DESC.equals(fieldInstruction.desc)) {
                fieldInstruction.name = newName;
            }
        }
    }

    private static void addHolderInitialization(ClassNode targetClass, List<FieldNode> fields) {
        MethodNode initializer = null;
        for (MethodNode method : targetClass.methods) {
            if ("<clinit>".equals(method.name) && "()V".equals(method.desc)) {
                initializer = method;
                break;
            }
        }
        if (initializer == null) {
            initializer = new MethodNode(Opcodes.ACC_STATIC, "<clinit>", "()V", null, null);
            initializer.instructions.add(new InsnNode(Opcodes.RETURN));
            initializer.maxStack = 0;
            initializer.maxLocals = 0;
            targetClass.methods.add(initializer);
        }

        final InsnList initialization = new InsnList();
        for (FieldNode field : fields) {
            initialization.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOLDER_HELPER, HOLDER_METHOD,
                    HOLDER_METHOD_DESC, false));
            initialization.add(new FieldInsnNode(Opcodes.PUTSTATIC, targetClass.name, field.name, HOLDER_DESC));
        }
        initializer.instructions.insert(initialization);
        if (initializer.maxStack < 1) {
            initializer.maxStack = 1;
        }
    }
}
