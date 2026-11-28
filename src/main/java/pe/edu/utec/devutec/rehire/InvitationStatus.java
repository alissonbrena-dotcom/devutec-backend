package pe.edu.utec.devutec.rehire;

// Estado de la invitación de «Volver a contratar»
public enum InvitationStatus {
    PENDING,   // Corren las 48 horas: solo el estudiante invitado ve el proyecto y puede postular
    ACCEPTED,  // El estudiante postuló a tiempo: el proyecto sigue siendo para él mientras el cliente decide
    EXPIRED,   // Pasaron las 48 horas sin respuesta: el proyecto ya es público
    DECLINED   // El estudiante no puede, o el cliente rechazó su propuesta: el proyecto ya es público
}
