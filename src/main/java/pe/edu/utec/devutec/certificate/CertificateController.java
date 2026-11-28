package pe.edu.utec.devutec.certificate;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class CertificateController {

    private final CertificateService service;

    // El cliente o el estudiante de un contrato terminado (se crea la primera vez)
    @GetMapping("/api/v1/contracts/{contractId}/certificate")
    public ResponseEntity<CertificateDTO> forContract(@PathVariable Long contractId) {
        return ResponseEntity.ok(service.forContract(contractId));
    }

    // Público: cualquiera verifica el certificado con su código (por ejemplo, desde un CV o LinkedIn)
    @GetMapping("/api/v1/certificates/{code}")
    public ResponseEntity<CertificateDTO> verify(@PathVariable String code) {
        return ResponseEntity.ok(service.verify(code));
    }
}
