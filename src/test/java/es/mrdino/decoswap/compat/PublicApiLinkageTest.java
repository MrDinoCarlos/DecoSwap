package es.mrdino.decoswap.compat;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.File;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.*;

class PublicApiLinkageTest {
  private final Map<String, Class<?>> classes = new HashMap<>();
  private final Set<String> checked = new HashSet<>();
  private final List<String> missing = new ArrayList<>();

  @Test
  void everyServerApiReferenceInTheBuiltPluginExistsOnThisPaperApi() throws Exception {
    String configured = System.getProperty("decoswap.main.classes", "build/classes/java/main");
    int count = 0;
    for (String directory : configured.split(java.util.regex.Pattern.quote(File.pathSeparator))) {
      try (var files = Files.walk(Path.of(directory))) {
        for (Path file : files.filter(p -> p.toString().endsWith(".class")).toList()) {
          count++;
          new ClassReader(Files.readAllBytes(file)).accept(new ClassVisitor(Opcodes.ASM9) {
            @Override
            public MethodVisitor visitMethod(int access, String name, String descriptor,
                String signature, String[] exceptions) {
              return new MethodVisitor(Opcodes.ASM9) {
                @Override
                public void visitMethodInsn(int opcode, String owner, String method,
                    String descriptor, boolean isInterface) {
                  checkMethod(owner, method, descriptor, isInterface);
                }

                @Override
                public void visitFieldInsn(int opcode, String owner, String field, String descriptor) {
                  checkField(owner, field, descriptor);
                }

                @Override
                public void visitInvokeDynamicInsn(String name, String descriptor,
                    Handle bootstrapMethod, Object... arguments) {
                  for (Object argument : arguments) {
                    if (!(argument instanceof Handle handle)) continue;
                    if (handle.getTag() <= Opcodes.H_PUTSTATIC)
                      checkField(handle.getOwner(), handle.getName(), handle.getDesc());
                    else checkMethod(handle.getOwner(), handle.getName(), handle.getDesc(), handle.isInterface());
                  }
                }
              };
            }
          }, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        }
      }
    }
    assertThat(count).as("actual compiled plugin classes must be checked").isGreaterThan(70);
    assertThat(checked.size()).as("server and Adventure references must be inspected").isGreaterThan(100);
    assertThat(missing).as("binary API references unavailable on this target").isEmpty();
  }

  private boolean api(String owner) {
    return owner.startsWith("org/bukkit/") || owner.startsWith("io/papermc/")
        || owner.startsWith("com/destroystokyo/") || owner.startsWith("net/kyori/")
        || owner.startsWith("org/joml/");
  }

  private Class<?> load(String owner) {
    return classes.computeIfAbsent(owner, key -> {
      try {
        return Class.forName(key.replace('/', '.'), false, getClass().getClassLoader());
      } catch (ClassNotFoundException failure) {
        throw new IllegalStateException("Missing API class " + key, failure);
      }
    });
  }

  private void checkMethod(String owner, String name, String descriptor, boolean isInterface) {
    String reference = owner + "." + name + descriptor;
    if (!api(owner) || !checked.add(reference)) return;
    try {
      Class<?> type = load(owner);
      if (type.isInterface() != isInterface) {
        missing.add(reference + " (class/interface kind changed)");
        return;
      }
      boolean exists = name.equals("<init>")
          ? Arrays.stream(type.getDeclaredConstructors()).anyMatch(c -> Type.getConstructorDescriptor(c).equals(descriptor))
          : Arrays.stream(type.getMethods()).anyMatch(m -> m.getName().equals(name)
              && Type.getMethodDescriptor(m).equals(descriptor))
              || (type.isInterface() && Arrays.stream(Object.class.getMethods()).anyMatch(m ->
                  m.getName().equals(name) && Type.getMethodDescriptor(m).equals(descriptor)));
      if (!exists) missing.add(reference);
    } catch (RuntimeException | LinkageError failure) {
      missing.add(reference + " (" + failure + ")");
    }
  }

  private void checkField(String owner, String name, String descriptor) {
    String reference = owner + "." + name + ":" + descriptor;
    if (!api(owner) || !checked.add(reference)) return;
    try {
      boolean exists = Arrays.stream(load(owner).getFields()).anyMatch(f -> f.getName().equals(name)
          && Modifier.isPublic(f.getModifiers()) && Type.getDescriptor(f.getType()).equals(descriptor));
      if (!exists) missing.add(reference);
    } catch (RuntimeException | LinkageError failure) {
      missing.add(reference + " (" + failure + ")");
    }
  }
}
