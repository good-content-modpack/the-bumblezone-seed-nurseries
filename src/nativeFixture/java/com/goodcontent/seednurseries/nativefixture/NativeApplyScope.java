package com.goodcontent.seednurseries.nativefixture;

import java.util.function.Consumer;

/** Nonshipping observation of one native apply. The original call is never retried. */
public final class NativeApplyScope {
    private NativeApplyScope() {}

    public static void run(Runnable begin, Runnable nativeApply, Runnable observeReturn,
                           Consumer<Throwable> failed, Runnable end) {
        try {
            begin.run();
            nativeApply.run();
            observeReturn.run();
        } catch (RuntimeException | Error failure) {
            failed.accept(failure);
            throw failure;
        } finally {
            end.run();
        }
    }
}
