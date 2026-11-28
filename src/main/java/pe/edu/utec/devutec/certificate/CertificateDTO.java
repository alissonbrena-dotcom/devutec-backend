package pe.edu.utec.devutec.certificate;

import java.time.LocalDate;
import java.util.List;

// Lo que muestra el certificado (público). Sin montos ni datos de contacto.
public record CertificateDTO(
        String code,
        String verifyUrl,
        String studentName,
        String university,
        String projectTitle,
        String category,
        String clientName,
        List<String> stages,
        LocalDate startedOn,
        LocalDate completedOn,
        Integer clientRating,
        String clientComment,
        LocalDate issuedOn
) {
}
