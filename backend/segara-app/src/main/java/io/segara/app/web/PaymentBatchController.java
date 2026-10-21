package io.segara.app.web;

import io.segara.app.web.dto.PaymentBatchResponse;
import io.segara.core.usecase.payment.batch.GetPaymentBatch;
import io.segara.core.usecase.payment.batch.ImportPaymentBatch;
import io.segara.core.usecase.payment.batch.ImportPaymentBatchCommand;
import io.segara.core.usecase.payment.batch.ListPaymentBatches;
import io.segara.domain.common.AccountId;
import io.segara.domain.common.PaymentBatchId;
import io.segara.domain.payments.batch.PaymentBatch;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/v1/payment-batches")
public class PaymentBatchController {

    private final ImportPaymentBatch importPaymentBatch;
    private final GetPaymentBatch getPaymentBatch;
    private final ListPaymentBatches listPaymentBatches;
    private final RequestIdentityResolver identity;

    public PaymentBatchController(
            ImportPaymentBatch importPaymentBatch,
            GetPaymentBatch getPaymentBatch,
            ListPaymentBatches listPaymentBatches,
            RequestIdentityResolver identity) {
        this.importPaymentBatch = importPaymentBatch;
        this.getPaymentBatch = getPaymentBatch;
        this.listPaymentBatches = listPaymentBatches;
        this.identity = identity;
    }

    @PostMapping(path = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('MAKER', 'ADMIN')")
    public PaymentBatchResponse importCsv(
            @RequestParam("file") MultipartFile file,
            @RequestParam("sourceAccountId") UUID sourceAccountId) {
        PaymentBatch batch = importPaymentBatch.execute(new ImportPaymentBatchCommand(
                identity.tenantId(),
                new AccountId(sourceAccountId),
                file.getOriginalFilename(),
                identity.userId(),
                contentOf(file)));
        return PaymentBatchResponse.from(batch);
    }

    @GetMapping
    public List<PaymentBatchResponse> list() {
        return listPaymentBatches.execute(identity.tenantId()).stream()
                .map(PaymentBatchResponse::from)
                .toList();
    }

    @GetMapping("/{batchId}")
    public PaymentBatchResponse get(@PathVariable String batchId) {
        return PaymentBatchResponse.from(getPaymentBatch.execute(
                identity.tenantId(), PaymentBatchId.of(batchId)));
    }

    private static byte[] contentOf(MultipartFile file) {
        try {
            return file.getBytes();
        } catch (IOException ex) {
            throw new IllegalStateException("could not read uploaded payment batch file", ex);
        }
    }
}
