package com.example.ordertracking.service;

import com.example.ordertracking.exception.ApplicationErrors;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;


@Slf4j
@Component
public class DeliveryProofStorage {
    static final long MAX_SIZE = 5L * 1024 * 1024;
    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G'};
    private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};

    private final Path root;

    public DeliveryProofStorage(@Value("${app.upload-dir:uploads}") String uploadDir) {
        this.root = Path.of(uploadDir).toAbsolutePath().normalize();
    }

    public void validate(MultipartFile file) {
        if (file == null || file.isEmpty() || file.getSize() > MAX_SIZE || detectExtension(file) == null) {
            throw ApplicationErrors.DELIVERY_PROOF_INVALID;
        }
    }

    public String save(String shipmentId, String kind, MultipartFile file) {
        String extension = detectExtension(file);
        String fileName = kind + "-" + UUID.randomUUID() + "." + extension;
        Path dir = root.resolve("shipments").resolve(shipmentId);
        Path target = dir.resolve(fileName);
        try {
            Files.createDirectories(dir);
            try (InputStream in = file.getInputStream()) {
                Files.copy(in, target);
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Không lưu được file " + fileName, e);
        }
        deleteOnRollback(target);
        return "/uploads/shipments/" + shipmentId + "/" + fileName;
    }

    /** Ảnh sản phẩm: công khai, phục vụ qua /uploads/products/**. */
    public String saveProductImage(MultipartFile file) {
        validate(file);
        String fileName = UUID.randomUUID() + "." + detectExtension(file);
        Path dir = root.resolve("products");
        try (InputStream in = file.getInputStream()) {
            Files.createDirectories(dir);
            Files.copy(in, dir.resolve(fileName));
        } catch (IOException e) {
            throw new UncheckedIOException("Không lưu được file " + fileName, e);
        }
        return "/uploads/products/" + fileName;
    }

    public Path resolve(String url) {
        return root.resolve(url.replaceFirst("^/uploads/", "")).normalize();
    }

    private void deleteOnRollback(Path file) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status != STATUS_COMMITTED) {
                    try {
                        Files.deleteIfExists(file);
                    } catch (IOException e) {
                        log.warn("Không xóa được file sau rollback: {}", file, e);
                    }
                }
            }
        });
    }

    private String detectExtension(MultipartFile file) {
        byte[] head = new byte[4];
        int read;
        try (InputStream in = file.getInputStream()) {
            read = in.readNBytes(head, 0, head.length);
        } catch (IOException e) {
            return null;
        }
        if (read >= 4 && startsWith(head, PNG)) {
            return "png";
        }
        if (read >= 3 && startsWith(head, JPEG)) {
            return "jpg";
        }
        return null;
    }

    private static boolean startsWith(byte[] data, byte[] prefix) {
        for (int i = 0; i < prefix.length; i++) {
            if (data[i] != prefix[i]) {
                return false;
            }
        }
        return true;
    }
}
