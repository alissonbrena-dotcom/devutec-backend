package pe.edu.utec.devutec.moderation;

import org.junit.jupiter.api.Test;
import pe.edu.utec.devutec.auth.domain.User;
import pe.edu.utec.devutec.exceptions.ApiException;
import pe.edu.utec.devutec.support.ContactFilter;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class ContactGuardChatTest {

    private final ReportService reports = mock(ReportService.class);
    private final ContactGuard guard = new ContactGuard(reports);
    private final User author = new User();

    @Test
    void phoneInChat_saysNotToShareIt_evenIfItAlsoSoundsLikeLeaving() {
        ApiException error = assertThrows(ApiException.class,
                () -> guard.checkInChat(author, "Contrato 1 (chat)", "Mi cel es 987654321"));
        assertEquals(ContactFilter.CHAT_CONTACT_MESSAGE, error.getMessage());
        verify(reports).recordBlocked(any(), any(), any());
    }

    @Test
    void emailInChat_saysNotToShareIt() {
        ApiException error = assertThrows(ApiException.class,
                () -> guard.checkInChat(author, "Contrato 1 (chat)", "escríbeme a ana@gmail.com"));
        assertEquals(ContactFilter.CHAT_CONTACT_MESSAGE, error.getMessage());
    }

    @Test
    void payingOutside_saysItIsNotAllowed() {
        ApiException error = assertThrows(ApiException.class,
                () -> guard.checkInChat(author, "Contrato 1 (chat)", "te cobro por Yape directo"));
        assertEquals(ContactFilter.LEAVE_MESSAGE, error.getMessage());
    }

    @Test
    void normalMessage_passes() {
        assertDoesNotThrow(() -> guard.checkInChat(author, "Contrato 1 (chat)", "¿Me avisas cuando subas la carta?"));
        verifyNoInteractions(reports);
    }
}
