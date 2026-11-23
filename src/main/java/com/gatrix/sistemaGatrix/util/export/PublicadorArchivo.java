package com.gatrix.sistemaGatrix.util.export;

import java.io.IOException;
import java.nio.file.*;

/** Publicación de documentos cerrados. No se utiliza en la emisión Word. */
public final class PublicadorArchivo {
    private PublicadorArchivo() { }
    @FunctionalInterface public interface Escritor { void escribir(Path temporal) throws IOException; }

    public static void publicar(Path destino, boolean reemplazarConfirmado, Escritor escritor,
                                Runnable antesDePublicar) throws IOException {
        if (destino == null) return; // Cancelación sin I/O.
        var absoluto = destino.toAbsolutePath().normalize();
        if (Files.isSymbolicLink(absoluto) || Files.isDirectory(absoluto))
            throw new IOException("Destino no válido para un documento.");
        if (!reemplazarConfirmado && Files.exists(absoluto, LinkOption.NOFOLLOW_LINKS))
            throw new FileAlreadyExistsException("El destino ya existe.");
        var temporal = Files.createTempFile(absoluto.getParent(),".gatrix-export-",".tmp");
        try {
            escritor.escribir(temporal);
            antesDePublicar.run();
            if (reemplazarConfirmado) {
                Files.move(temporal,absoluto,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
            } else {
                // ATOMIC_MOVE puede reemplazar aun sin REPLACE_EXISTING. Un enlace duro publica
                // exclusivamente un nombre nuevo y falla si otro archivo apareció mientras se generaba.
                Files.createLink(absoluto,temporal);
            }
        } finally {
            Files.deleteIfExists(temporal);
        }
    }
}
