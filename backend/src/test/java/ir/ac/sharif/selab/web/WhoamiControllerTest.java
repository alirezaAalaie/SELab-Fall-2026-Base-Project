package ir.ac.sharif.selab.web;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class WhoamiControllerTest {

    private final WhoamiController controller = new WhoamiController();

    @Test
    void negativeDelayIsRejectedWithBadRequest() {
        assertThatThrownBy(() -> controller.whoami(-5))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void zeroDelayReturnsResponseWithInstanceAndVersion() {
        WhoamiController.WhoamiResponse response = controller.whoami(0);
        assertThat(response.delayMs()).isEqualTo(0L);
        assertThat(response.instance()).isNotBlank();
        assertThat(response.version()).isNotBlank();
        assertThat(response.timestamp()).isNotBlank();
    }
}
