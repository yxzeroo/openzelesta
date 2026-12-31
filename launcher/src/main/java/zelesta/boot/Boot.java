package zelesta.boot;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.lang.reflect.Method;
import java.net.MalformedURLException;
import java.net.URI;
import java.net.URL;
import java.net.URLClassLoader;
import java.net.URLConnection;
import java.net.URLStreamHandler;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.Enumeration;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.jar.Attributes.Name;
import java.util.jar.JarEntry;
import java.util.jar.JarInputStream;
import java.util.jar.Manifest;
import java.util.stream.Stream;

public final class Boot {
    private static volatile Map<String, byte[]> resources = Collections.emptyMap();

    private Boot() {
    }

    private static URL[] dependencyJars() throws IOException {
        Path path;
        try {
            path = Path.of(Boot.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        } catch (Exception exception) {
            throw new IOException("Boot location unavailable", exception);
        }

        URL[] urls;
        try (Stream<Path> stream = Files.list(path.getParent())) {
            urls = stream.filter(path2 -> path2.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".jar")).map(path3 -> {
                try {
                    return path3.toUri().toURL();
                } catch (IOException exception2) {
                    throw new UncheckedIOException(exception2);
                }
            }).toArray(URL[]::new);
        }

        return urls;
    }

    public static void main(String[] args) {
        int exitCode = 70;

        try {
            // Vendor NativeGuard loading & runtime checks disabled (NativeGuard class kept).

            byte[] jarBytes = System.in.readAllBytes();
            Map<String, byte[]> entries = new ConcurrentHashMap<>();
            String mainClass = null;

            try (JarInputStream jar = new JarInputStream(new ByteArrayInputStream(jarBytes))) {
                Manifest manifest = jar.getManifest();
                if (manifest != null) {
                    mainClass = manifest.getMainAttributes().getValue(Name.MAIN_CLASS);
                }

                JarEntry nextJarEntry;
                while ((nextJarEntry = jar.getNextJarEntry()) != null) {
                    if (!nextJarEntry.isDirectory()) {
                        String name = nextJarEntry.getName();
                        if (name.startsWith("/")) {
                            name = name.substring(1);
                        }

                        entries.put(name, jar.readAllBytes());
                        jar.closeEntry();
                    }
                }
            } finally {
                Arrays.fill(jarBytes, (byte)0);
            }

            if (args.length > 0) {
                mainClass = args[0];
            }

            if (mainClass == null) {
                throw new IllegalStateException("Main-Class not found");
            }

            try {
                URL.setURLStreamHandlerFactory(protocol -> "zelestamem".equals(protocol) ? new MemoryUrlHandler() : null);
            } catch (Error ignored) {
            }

            resources = entries;
            URLClassLoader dependencies = new URLClassLoader(dependencyJars(), Boot.class.getClassLoader());
            MemoryClassLoader loader = new MemoryClassLoader(dependencies, entries);
            Thread.currentThread().setContextClassLoader(loader);

            Method main = Class.forName(mainClass, true, loader).getMethod("main", String[].class);
            String[] mainArgs = args.length > 0 ? Arrays.copyOfRange(args, 1, args.length) : new String[0];
            main.invoke(null, (Object)mainArgs);
            exitCode = 0;
        } catch (Throwable throwable) {
            throwable.printStackTrace();
        }

        System.exit(exitCode);
    }

    private static final class MemoryClassLoader extends ClassLoader {
        private final Map<String, byte[]> entries;

        MemoryClassLoader(ClassLoader classLoader, Map<String, byte[]> entries) {
            super(classLoader);
            this.entries = entries;
        }

        @Override
        protected Class<?> findClass(String text) throws ClassNotFoundException {
            byte[] bytes = this.entries.remove(text.replace('.', '/') + ".class");
            if (bytes == null) {
                throw new ClassNotFoundException(text);
            } else {
                Class<?> classValue;
                try {
                    classValue = this.defineClass(text, bytes, 0, bytes.length);
                } finally {
                    Arrays.fill(bytes, (byte)0);
                }

                return classValue;
            }
        }

        @Override
        protected URL findResource(String text) {
            String text2 = text.startsWith("/") ? text.substring(1) : text;
            if (text2.endsWith(".class")) {
                return null;
            } else {
                byte[] bytes = this.entries.get(text2);
                if (bytes == null) {
                    return null;
                } else {
                    try {
                        return URL.of(URI.create("zelestamem:/" + text2), new MemoryUrlHandler());
                    } catch (MalformedURLException exception) {
                        return null;
                    }
                }
            }
        }

        @Override
        protected Enumeration<URL> findResources(String text) {
            URL resource = this.findResource(text);
            return resource == null ? Collections.emptyEnumeration() : Collections.enumeration(Collections.singletonList(resource));
        }

        @Override
        public InputStream getResourceAsStream(String text) {
            String text2 = text.startsWith("/") ? text.substring(1) : text;
            if (text2.endsWith(".class")) {
                return super.getResourceAsStream(text);
            } else {
                byte[] bytes = this.entries.get(text2);
                return (bytes != null ? new ByteArrayInputStream(bytes) : super.getResourceAsStream(text));
            }
        }
    }

    private static final class MemoryUrlHandler extends URLStreamHandler {
        @Override
        protected URLConnection openConnection(URL url) {
            String path = url.getPath();
            if (path.startsWith("/")) {
                path = path.substring(1);
            }

            final byte[] bytes = path.endsWith(".class") ? null : Boot.resources.get(path);
            return new URLConnection(url) {
                @Override
                public void connect() {
                }

                @Override
                public InputStream getInputStream() {
                    return new ByteArrayInputStream(bytes == null ? new byte[0] : bytes);
                }
            };
        }
    }
}
