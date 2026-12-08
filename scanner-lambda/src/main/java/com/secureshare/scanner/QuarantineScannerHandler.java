package com.secureshare.scanner;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.LambdaLogger;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import com.amazonaws.services.lambda.runtime.events.S3Event;
import com.amazonaws.services.lambda.runtime.events.models.s3.S3EventNotification.S3EventNotificationRecord;
import software.amazon.awssdk.core.ResponseBytes;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.*;

public class QuarantineScannerHandler implements RequestHandler<S3Event, String> {

    private final S3Client s3Client;
    private final VirusTotalClient virusTotalClient;
    private final DatabaseStatusUpdater dbUpdater;
    private final String cleanBucket;

    public QuarantineScannerHandler() {
        String region = System.getenv().getOrDefault("AWS_REGION", "eu-central-1");
        this.s3Client = S3Client.builder()
                .region(Region.of(region))
                .build();
        this.virusTotalClient = new VirusTotalClient();
        this.dbUpdater = new DatabaseStatusUpdater();
        this.cleanBucket = System.getenv("CLEAN_BUCKET_NAME");
    }

    @Override
    public String handleRequest(S3Event s3Event, Context context) {
        LambdaLogger logger = context.getLogger();

        for (S3EventNotificationRecord record : s3Event.getRecords()) {
            String sourceBucket = record.getS3().getBucket().getName();
            String objectKey = record.getS3().getObject().getUrlDecodedKey();

            logger.log("Rozpoczynam analizę pliku z kwarantanny: " + sourceBucket + "/" + objectKey + "\n");

            try {
                dbUpdater.updateStatus(objectKey, "SCANNING");

                ResponseBytes<GetObjectResponse> objectBytes = s3Client.getObjectAsBytes(
                        GetObjectRequest.builder()
                                .bucket(sourceBucket)
                                .key(objectKey)
                                .build()
                );
                byte[] rawBytes = objectBytes.asByteArray();
                String contentType = objectBytes.response().contentType();

                boolean infected = virusTotalClient.isMalicious(rawBytes, logger);

                if (infected) {
                    deleteFromBucket(sourceBucket, objectKey);
                    dbUpdater.updateStatus(objectKey, "INFECTED");
                    logger.log("ALARM: Plik " + objectKey + " jest zainfekowany i został usunięty.\n");
                } else {
                    // Zapis do CleanBucket z wymuszonym szyfrowaniem po stronie AWS (SSE-S3 AES-256)
                    s3Client.putObject(
                            PutObjectRequest.builder()
                                    .bucket(cleanBucket)
                                    .key(objectKey)
                                    .contentType(contentType)
                                    .serverSideEncryption(ServerSideEncryption.AES256)
                                    .build(),
                            RequestBody.fromBytes(rawBytes)
                    );

                    deleteFromBucket(sourceBucket, objectKey);
                    dbUpdater.updateStatus(objectKey, "CLEAN");
                    logger.log("SUKCES: Plik " + objectKey + " przeskanowany i zapisany z szyfrowaniem SSE-S3.\n");
                }

            } catch (Exception e) {
                logger.log("BŁĄD podczas przetwarzania pliku " + objectKey + ": " + e.getMessage() + "\n");
                try {
                    dbUpdater.updateStatus(objectKey, "FAILED");
                } catch (Exception dbEx) {
                    logger.log("Nie udało się zapisać statusu FAILED w bazie: " + dbEx.getMessage() + "\n");
                }
                throw new RuntimeException(e);
            }
        }

        return "Przetworzono zdarzenia S3: " + s3Event.getRecords().size();
    }

    private void deleteFromBucket(String bucket, String key) {
        s3Client.deleteObject(DeleteObjectRequest.builder()
                .bucket(bucket)
                .key(key)
                .build());
    }
}