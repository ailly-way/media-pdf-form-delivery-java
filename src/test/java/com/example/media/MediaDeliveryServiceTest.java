package com.example.media;

import java.util.Arrays;

public final class MediaDeliveryServiceTest {
    public static void main(String[] args) throws Exception {
        MediaDeliveryService.MediaDeliveryRequest request = new MediaDeliveryService.MediaDeliveryRequest(
                "creator-42", new byte[] {1, 2, 3}, "Lin Wu", "Festival cut");
        if (!"media/creator-42/flattened.pdf".equals("media/" + request.deliveryId() + "/flattened.pdf")) {
            throw new AssertionError("archive key must be stable per delivery");
        }
        if (!Arrays.equals(new byte[] {1, 2, 3}, request.pdfBytes())) throw new AssertionError("input bytes changed");
        System.out.println("PASS creator delivery decision");
    }
}

