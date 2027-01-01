package com.example.shop.order;

import java.math.BigDecimal;
import org.springframework.jdbc.core.simple.JdbcClient;

/** Adds a "refund owed" line when a paid order is cancelled. Does nothing if the order was never paid. */
public final class RefundDue {
    private RefundDue() {}

    /** Returns the amount that goes back to the customer (zero when nothing was paid or the fee takes it all). */
    public static BigDecimal create(JdbcClient jdbc, long orderId, BigDecimal feePercent, BigDecimal feeMin) {
        var paid = jdbc.sql("select coalesce(sum(coalesce(upi_amount, amount)), 0) from payment where order_id = :o and method = 'ONLINE' and status = 'PAID'")
                .param("o", orderId).query(BigDecimal.class).single();
        if (paid.signum() <= 0) return BigDecimal.ZERO;
        var fee = CancelMath.fee(paid, feePercent, feeMin);
        var back = paid.subtract(fee);
        if (back.signum() > 0) {
            jdbc.sql("insert into refund_due(order_id, amount, fee) values (:o, :a, :f) on conflict (order_id) do nothing")
                    .param("o", orderId).param("a", back).param("f", fee).update();
        }
        return back;
    }
}
