package com.aflac.Java_Aws_Aflac_Application.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;

@Configuration
public class S3Config {


    @Value("${cloud.aws.region.static}")
    private String awsRegion;

    @Bean
    public S3Client s3Client() {
        return S3Client.builder()
                .region(Region.of(awsRegion))
                .credentialsProvider(DefaultCredentialsProvider.create())
                .build();
    }

//    @Bean("s3Client")
//    //@Profile("local")
//    public S3Client s3Client(
//            @Value("${cloud.aws.region.static}") String region,
//            @Value("${cloud.aws.credentials.access-key}") String accessKey,
//            @Value("${cloud.aws.credentials.secret-key}") String secretKey) {
//        System.out.println("Creating S3 client for local profile");
//        AwsBasicCredentials credentials = AwsBasicCredentials.create(accessKey, secretKey);
//        return S3Client.builder()
//                .region(Region.of(region))
//                .credentialsProvider(StaticCredentialsProvider.create(credentials))
//                .build();
//    }

}
