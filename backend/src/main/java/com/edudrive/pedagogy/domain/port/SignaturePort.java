// SignaturePort.java (nouveau)
package com.edudrive.pedagogy.domain.port;
import java.util.Optional;
public interface SignaturePort {
    void save(Long assessmentId, byte[] png);
    Optional<byte[]> find(Long assessmentId);
}