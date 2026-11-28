package pe.edu.utec.devutec.service;

import org.junit.jupiter.api.Test;
import pe.edu.utec.devutec.exceptions.ApiException;
import pe.edu.utec.devutec.model.contract.Contract;
import pe.edu.utec.devutec.model.contract.ContractStage;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// Reparto del pago por etapas que propone el estudiante al postular
class StageProposalTest {

    @Test
    void validProposalIsSaved() {
        assertThat(ContractStagePlan.validateProposal(List.of(15, 25, 35, 15))).isEqualTo("15,25,35,15");
    }

    @Test
    void standardOrEmptyIsNull() {
        assertThat(ContractStagePlan.validateProposal(null)).isNull();
        assertThat(ContractStagePlan.validateProposal(List.of(10, 30, 40, 10))).isNull();
    }

    @Test
    void eachPaymentPartKeepsItsTotal() {
        assertThatThrownBy(() -> ContractStagePlan.validateProposal(List.of(20, 30, 30, 10)))
                .isInstanceOf(ApiException.class).hasMessageContaining("40 %");
    }

    @Test
    void stagesNeedAMinimum() {
        assertThatThrownBy(() -> ContractStagePlan.validateProposal(List.of(0, 40, 40, 10)))
                .isInstanceOf(ApiException.class).hasMessageContaining("5 %");
    }

    @Test
    void contractUsesTheProposedPercents() {
        Contract contract = new Contract();
        ContractStagePlan.addStages(contract, new BigDecimal("1000"), LocalDate.now().plusDays(30),
                ContractStagePlan.percentsOf("15,25,35,15"));

        assertThat(contract.getStages()).extracting(ContractStage::getPercentage).containsExactly(15, 25, 35, 15);
        assertThat(contract.getStages()).extracting(ContractStage::getAmount)
                .containsExactly(new BigDecimal("150.00"), new BigDecimal("250.00"), new BigDecimal("350.00"), new BigDecimal("150.00"));
        assertThat(ContractStagePlan.emergencyFund(contract, new BigDecimal("1000"))).isEqualByComparingTo("100");
    }
}
