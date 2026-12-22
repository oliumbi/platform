package ch.oliumbi.platform.jublawoma.donations;

import java.math.BigDecimal;

final class DonationDecimals {

    private DonationDecimals() {
    }

    static boolean validIncrement(String quantity, String step) {
        var value = new BigDecimal(quantity);
        var increment = new BigDecimal(step);
        if (increment.signum() <= 0) {
            return false;
        }
        return value.remainder(increment).compareTo(BigDecimal.ZERO) == 0;
    }

    static String remaining(String quantity, String committed) {
        var remaining = new BigDecimal(quantity).subtract(new BigDecimal(committed));
        if (remaining.signum() <= 0) {
            return "0";
        }
        return remaining.toPlainString();
    }
}
