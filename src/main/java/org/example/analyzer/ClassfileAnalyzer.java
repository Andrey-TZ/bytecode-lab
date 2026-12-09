package org.example.analyzer;

import org.example.Result;

import java.io.IOException;
import java.lang.classfile.*;
import java.lang.classfile.instruction.InvokeInstruction;
import java.lang.reflect.AccessFlag;
import java.util.*;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;

public class ClassfileAnalyzer {
    private final Map<String, ClassModel> classes = new HashMap<>();

    public Result analyze(JarFile jar) {
        classes.clear();
        Enumeration<JarEntry> enumeration = jar.entries();

        while (enumeration.hasMoreElements()) {
            JarEntry entry = enumeration.nextElement();
            String name = entry.getName();
            if (entry.isDirectory() || !name.endsWith(".class") || name.startsWith("META-INF/")) {
                continue;
            }
            try (var input = jar.getInputStream(entry)) {
                ClassModel classModel = ClassFile.of().parse(input.readAllBytes());
                classes.put(classModel.thisClass().asInternalName(), classModel);
            } catch (IOException e) {
                throw new RuntimeException(e);
            }

        }
        return analyze();
    }

    private Result analyze() {
        Result result = new Result();
        var declaredMethods = new HashSet<MethodSignature>();
        var overriddenMethods = new HashSet<MethodSignature>();

        for (var entry : classes.entrySet()) {
            String name = entry.getKey();
            ClassModel classModel = entry.getValue();

            if (classModel.isModuleInfo() || classModel.flags().has(AccessFlag.INTERFACE)) continue;

            Result.ABC abc = new Result.ABC();
            result.getAbcPerClass().put(classModel.getClass().getName(), abc);
            result.setFieldCounter(result.getFieldCounter() + classModel.fields().size());

            for (var method : classModel.methods()) {
                analyzeMethod(method, result, abc);

                var flags = method.flags();
                if (flags.has(AccessFlag.BRIDGE)) {
                    if (overridesJvmMethods(method, classModel)) {
                        bridgeTarget(method, name).ifPresent(overriddenMethods::add);
                    }
                } else if (isInstanceMethod(method) && !flags.has(AccessFlag.SYNTHETIC)) {
                    var signature = new MethodSignature(name, method.methodName().stringValue(),
                            method.methodType().stringValue());
                    declaredMethods.add(signature);
                    if (overridesJvmMethods(method, classModel)) {
                        overriddenMethods.add(signature);
                    }
                }
            }
        }
        overriddenMethods.retainAll(declaredMethods);
        result.setOverridedCounter(overriddenMethods.size());
        return result;
    }

    private static Optional<MethodSignature> bridgeTarget(MethodModel bridge, String owner) {
        var code = bridge.code();
        if (code.isEmpty()) return Optional.empty();

        String methodName = bridge.methodName().stringValue();
        for (var element : code.get()) {
            if (element instanceof InvokeInstruction invoke
                    && invoke.owner().asInternalName().equals(owner)
                    && invoke.name().equalsString(methodName)) {
                return Optional.of(new MethodSignature(owner, methodName, invoke.type().stringValue()));
            }
        }
        return Optional.empty();
    }

    private record MethodSignature(String owner, String name, String descriptor) {}

    public boolean overridesJvmMethods(MethodModel method, ClassModel classModel) {
        if (!isInstanceMethod(method)) return false;

        String owner = classModel.thisClass().asInternalName();
        String methodName = method.methodName().stringValue();
        String descriptor = method.methodType().stringValue();

        var pending = new ArrayDeque<String>();
        var visited = new HashSet<String>();
        pending.add(owner);

        while (!pending.isEmpty()) {
            String name = pending.removeFirst();
            ClassModel type = classes.get(name);

            if (type == null || !visited.add(name)) {
                continue;
            }

            if (!name.equals(owner)) {
                for (MethodModel candidate : type.methods()) {
                    var flags = candidate.flags();
                    if (isInstanceMethod(candidate) &&
                            !flags.has(AccessFlag.FINAL) &&
                            candidate.methodName().equalsString(methodName) &&
                            candidate.methodType().equalsString(descriptor) &&
                            (
                                    flags.has(AccessFlag.PUBLIC) ||
                                            flags.has(AccessFlag.PROTECTED) ||
                                            packageName(name).equals(packageName(owner))
                            )
                    ) {
                        return true;
                    }
                }
            }
            if (!type.flags().has(AccessFlag.INTERFACE)) {
                type.superclass().ifPresent(parent -> pending.add(parent.asInternalName()));
            }
            for (var iface : type.interfaces()) {
                pending.add(iface.asInternalName());
            }
        }
        return false;
    }

    static boolean isInstanceMethod(MethodModel method) {
        return !method.methodName().equalsString("<init>")
                && !method.methodName().equalsString("<clinit>")
                && !method.flags().has(AccessFlag.STATIC)
                && !method.flags().has(AccessFlag.PRIVATE);
    }

    static String packageName(String internalName) {
        return internalName.substring(0, internalName.lastIndexOf('/') + 1);
    }

    public void analyzeMethod(MethodModel method, Result result, Result.ABC abc) {
        Optional<CodeModel> codeModelOptional = method.code();
        if (codeModelOptional.isEmpty()) return;
        var codeModel = codeModelOptional.get();
        int a = 0;
        int b = 0;
        int c = 0;
        for (var element : codeModel) {
            if (!(element instanceof Instruction insn)) {
                continue;
            }

            switch (insn.opcode().kind()) {
                case STORE, INCREMENT -> a++;
                case INVOKE, INVOKE_DYNAMIC -> b++;
                case TABLE_SWITCH, LOOKUP_SWITCH -> c++;
                case BRANCH -> {
                    if (insn.opcode().name().startsWith("IF")) {
                        c++;
                    }
                }
                default -> {
                }
            }
        }
        abc.update(a, b, c);

    }


}
