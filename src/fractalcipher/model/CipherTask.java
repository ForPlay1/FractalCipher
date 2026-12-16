package fractalcipher.model;

import fractalcipher.config.CipherMode;
import fractalcipher.config.DiffusionMode;
import fractalcipher.config.PermutationMode;
import fractalcipher.domain.EncryptionMode;

import java.io.File;
import java.util.Set;

public record CipherTask(
        CipherMode mode,
        PermutationMode perm,
        DiffusionMode diff,
        File input,
        File outputDir,
        Set<File> skipFiles,
        String targetIp,
        EncryptionMode encryptionMode
) {}