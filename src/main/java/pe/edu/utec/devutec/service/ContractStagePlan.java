package pe.edu.utec.devutec.service;

import pe.edu.utec.devutec.model.contract.Contract;
import pe.edu.utec.devutec.model.contract.ContractStage;
import pe.edu.utec.devutec.model.contract.StageStatus;

import org.springframework.http.HttpStatus;
import pe.edu.utec.devutec.exceptions.ApiException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;

// Arma las etapas de un contrato y calcula cuánto vale cada una.
// Pago 1 (50 %): Descubrimiento + Diseño (40 %) y 10 % de bolsa de emergencia.
// Pago 2 (50 %): Desarrollo + Entrega final.
public final class ContractStagePlan {

    // Porcentaje del contrato que se guarda como bolsa de emergencia (no es una etapa)
    public static final int EMERGENCY_FUND_PERCENT = 10;

    record StageTemplate(String name, int percentage, int paymentPart) {
    }

    static final List<StageTemplate> DEFAULT_STAGES = List.of(
            new StageTemplate("Descubrimiento", 10, 1),
            new StageTemplate("Diseño", 30, 1),
            new StageTemplate("Desarrollo", 40, 2),
            new StageTemplate("Entrega final", 10, 2)
    );

    // Contratos creados antes de las etapas: una sola etapa con todo el monto
    static final StageTemplate SINGLE_STAGE = new StageTemplate("Trabajo completo", 100, 1);

    private ContractStagePlan() {
    }

    // Mínimo de cada etapa cuando el estudiante propone el reparto
    public static final int MIN_STAGE_PERCENT = 5;
    public static final int PART_ONE_PERCENT = 40;
    public static final int PART_TWO_PERCENT = 50;

    // Reparto que propone el estudiante: 4 números (Descubrimiento, Diseño, Desarrollo, Entrega final).
    // Cada parte del pago queda igual: Descubrimiento + Diseño = 40 (más la bolsa de 10 = pago 1 del 50 %) y
    // Desarrollo + Entrega final = 50 (pago 2). Devuelve el texto para guardar o null si usa el estándar.
    public static String validateProposal(List<Integer> percents) {
        if (percents == null || percents.isEmpty()) return null;
        if (percents.size() != 4 || percents.stream().anyMatch(p -> p == null || p < MIN_STAGE_PERCENT)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Cada etapa tiene que valer al menos " + MIN_STAGE_PERCENT + " %");
        }
        if (percents.get(0) + percents.get(1) != PART_ONE_PERCENT || percents.get(2) + percents.get(3) != PART_TWO_PERCENT) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Descubrimiento y Diseño tienen que sumar 40 %, y Desarrollo y Entrega final 50 %");
        }
        List<Integer> standard = DEFAULT_STAGES.stream().map(StageTemplate::percentage).toList();
        return percents.equals(standard) ? null
                : percents.stream().map(String::valueOf).collect(java.util.stream.Collectors.joining(","));
    }

    // Porcentajes guardados ("10,30,40,10") o el estándar si no hay
    public static List<Integer> percentsOf(String saved) {
        if (saved == null || saved.isBlank()) {
            return DEFAULT_STAGES.stream().map(StageTemplate::percentage).toList();
        }
        return java.util.Arrays.stream(saved.split(",")).map(String::trim).map(Integer::valueOf).toList();
    }

    // Crea las etapas con el reparto acordado (los nombres y la parte del pago no cambian)
    public static void addStages(Contract contract, BigDecimal price, LocalDate deadline, List<Integer> percents) {
        List<StageTemplate> templates = new java.util.ArrayList<>();
        for (int i = 0; i < DEFAULT_STAGES.size(); i++) {
            StageTemplate base = DEFAULT_STAGES.get(i);
            int percent = percents != null && percents.size() == DEFAULT_STAGES.size() ? percents.get(i) : base.percentage();
            templates.add(new StageTemplate(base.name(), percent, base.paymentPart()));
        }
        addStages(contract, templates, price, LocalDate.now(), deadline);
        contract.getStages().get(0).setStatus(StageStatus.IN_PROGRESS);
    }

    // Crea las etapas de un contrato nuevo. Los montos salen del precio aceptado y las fechas se reparten
    // entre hoy y el plazo acordado según cuánto vale cada etapa.
    public static void addDefaultStages(Contract contract, BigDecimal price, LocalDate deadline) {
        addStages(contract, DEFAULT_STAGES, price, LocalDate.now(), deadline);
        contract.getStages().get(0).setStatus(StageStatus.IN_PROGRESS);
    }

    // Contratos creados antes de las etapas: una sola etapa del 100 %, en el estado que corresponde al contrato
    public static void addSingleStage(Contract contract) {
        addStages(contract, List.of(SINGLE_STAGE), contract.getPayment().getAmount(), null, null);
        ContractStage stage = contract.getStages().get(0);
        stage.setStatus(switch (contract.getStatus()) {
            case IN_PROGRESS -> StageStatus.IN_PROGRESS;
            case DELIVERED -> StageStatus.DELIVERED;
            case CONFIRMED -> StageStatus.APPROVED;
            case CANCELLED -> StageStatus.CANCELLED;
        });
        stage.setDueDate(contract.getApplication().getProject().getDeadline());
        stage.setDeliveryUrl(contract.getDeliveryUrl());
        stage.setDeliveryNote(contract.getDeliveryNote());
        stage.setDeliveredAt(contract.getDeliveredAt());
    }

    static void addStages(Contract contract, List<StageTemplate> templates, BigDecimal price,
                          LocalDate start, LocalDate deadline) {
        int totalPercent = templates.stream().mapToInt(StageTemplate::percentage).sum();
        long days = deadline == null ? 0 : Math.max(1, ChronoUnit.DAYS.between(start, deadline));
        int accumulated = 0;
        for (int i = 0; i < templates.size(); i++) {
            StageTemplate template = templates.get(i);
            accumulated += template.percentage();

            ContractStage stage = new ContractStage();
            stage.setPosition(i + 1);
            stage.setName(template.name());
            stage.setPercentage(template.percentage());
            stage.setAmount(percentOf(price, template.percentage()));
            stage.setPaymentPart(template.paymentPart());
            stage.setStatus(StageStatus.PENDING);
            if (deadline != null) {
                boolean last = i == templates.size() - 1;
                stage.setDueDate(last ? deadline : start.plusDays(Math.round((double) days * accumulated / totalPercent)));
            }
            contract.addStage(stage);
        }
    }

    // La etapa en la que se está trabajando: la primera que no está aprobada ni cancelada
    public static Optional<ContractStage> currentStage(Contract contract) {
        return contract.getStages().stream()
                .filter(stage -> stage.getStatus() != StageStatus.APPROVED && stage.getStatus() != StageStatus.CANCELLED)
                .findFirst();
    }

    public static boolean isLastStage(Contract contract, ContractStage stage) {
        return contract.getStages().get(contract.getStages().size() - 1) == stage;
    }

    // Lo que queda del monto después de sumar las etapas: la bolsa de emergencia (0 si es una sola etapa)
    public static BigDecimal emergencyFund(Contract contract, BigDecimal price) {
        if (contract.getStages().isEmpty() || price == null) {
            return BigDecimal.ZERO;
        }
        BigDecimal stagesTotal = contract.getStages().stream()
                .map(ContractStage::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return price.subtract(stagesTotal).max(BigDecimal.ZERO);
    }

    // Suma de las etapas que el cliente ya aprobó, con los montos del contrato: lo que pagó el cliente por ellas,
    // comisión incluida (no lo que recibe el estudiante)
    public static BigDecimal releasedAmount(Contract contract) {
        return contract.getStages().stream()
                .filter(stage -> stage.getStatus() == StageStatus.APPROVED)
                .map(ContractStage::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    static BigDecimal percentOf(BigDecimal price, int percent) {
        return price.multiply(BigDecimal.valueOf(percent)).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
    }
}
