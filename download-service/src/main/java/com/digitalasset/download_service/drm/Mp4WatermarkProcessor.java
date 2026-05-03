package com.digitalasset.download_service.drm;

import org.mp4parser.IsoFile;
import org.mp4parser.Box;
import org.mp4parser.boxes.iso14496.part12.UserDataBox;
import org.mp4parser.support.AbstractBox;
import org.springframework.stereotype.Component;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.channels.Channels;
import java.nio.channels.WritableByteChannel;
import java.nio.charset.StandardCharsets;

@Component
public class Mp4WatermarkProcessor implements WatermarkProcessor {

    @Override
    public boolean supports(String mimeType) {
        return "video/mp4".equalsIgnoreCase(mimeType);
    }

    @Override
    public InputStream process(InputStream input, String fingerprintPayload) throws Exception {
        File tempInput = File.createTempFile("mp4_in_", ".mp4");
        try (FileOutputStream fos = new FileOutputStream(tempInput)) {
            input.transferTo(fos);
        }

        File tempOutput = File.createTempFile("mp4_out_", ".mp4");

        try (IsoFile isoFile = new IsoFile(tempInput.getAbsolutePath())) {

            // ===== 1. Tìm hoặc tạo udta =====
            UserDataBox udta = null;
            for (Box box : isoFile.getBoxes()) {
                if (box instanceof UserDataBox) {
                    udta = (UserDataBox) box;
                    break;
                }
            }

            if (udta == null) {
                udta = new UserDataBox();
                isoFile.addBox(udta);
            }

            // ===== 2. Tạo custom WMID box =====
            WmidBox wmid = new WmidBox();
            wmid.setData(fingerprintPayload.getBytes(StandardCharsets.UTF_8));

            // ===== 3. Add vào udta =====
            udta.addBox(wmid);

            // ===== 4. Ghi file =====
            try (FileOutputStream fos = new FileOutputStream(tempOutput)) {
                WritableByteChannel channel = Channels.newChannel(fos);
                isoFile.getBox(channel);
            }
        }

        // ===== 5. Return stream + auto cleanup =====
        return new FileInputStream(tempOutput) {
            @Override
            public void close() throws IOException {
                super.close();
                tempInput.delete();
                tempOutput.delete();
            }
        };
    }

    // ===== Custom Box "wmid" =====
    public static class WmidBox extends AbstractBox {

        private byte[] data;

        public WmidBox() {
            super("wmid"); // 4-char box type
        }

        public void setData(byte[] data) {
            this.data = data;
        }

        public byte[] getData() {
            return data;
        }

        @Override
        protected long getContentSize() {
            return data != null ? data.length : 0;
        }

        @Override
        protected void getContent(ByteBuffer byteBuffer) {
            if (data != null) {
                byteBuffer.put(data);
            }
        }

        @Override
        protected void _parseDetails(ByteBuffer content) {
            data = new byte[content.remaining()];
            content.get(data);
        }
    }
}