package pe.edu.utec.devutec.rehire;

// Un estudiante con el que el cliente ya terminó un contrato (a quien puede volver a contratar)
public record RehireCandidateDTO(Long userId, String nombre, String lastProjectTitle, Long lastContractId) {
}
