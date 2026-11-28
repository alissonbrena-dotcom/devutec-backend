package pe.edu.utec.devutec.metrics;

import java.math.BigDecimal;

// Membresías del panel de métricas. Los 3 primeros meses son gratis (empiezan con el primer dato de la web)
// y después el cliente elige Básico o Pro. Se cobran con una suscripción mensual de Stripe.
public enum MetricsPlan {
    NONE(BigDecimal.ZERO, BigDecimal.ZERO, "Sin plan"),
    BASIC(new BigDecimal("19.00"), new BigDecimal("14.00"), "Métricas DEVUTEC · Básico"),
    PRO(new BigDecimal("39.00"), new BigDecimal("29.00"), "Métricas DEVUTEC · Pro");

    private final BigDecimal monthlyPrice;
    // Precio desde la segunda web con plan pagado del mismo cliente (~25 % menos). El costo extra de una web más es
    // casi solo la comisión de Stripe: el servidor y el plan gratis de Amplitude alcanzan para muchas webs.
    private final BigDecimal additionalSitePrice;
    private final String productName;

    MetricsPlan(BigDecimal monthlyPrice, BigDecimal additionalSitePrice, String productName) {
        this.monthlyPrice = monthlyPrice;
        this.additionalSitePrice = additionalSitePrice;
        this.productName = productName;
    }

    public BigDecimal additionalSitePrice() {
        return additionalSitePrice;
    }

    // Lo que paga esta web: precio normal, o el de web adicional si el cliente ya paga otra
    public BigDecimal priceFor(boolean additionalSite) {
        return additionalSite ? additionalSitePrice : monthlyPrice;
    }

    public BigDecimal monthlyPrice() {
        return monthlyPrice;
    }

    public String productName() {
        return productName;
    }
}
