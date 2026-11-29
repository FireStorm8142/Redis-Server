package RDB;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public class RDBParser {

    Path path;
    int pointer = 0;

    public RDBParser(String dir, String dbFileName) {
        path = Path.of(dir, dbFileName);
        parse();
    }

    public void parse() {
        try {
            byte[] data = Files.readAllBytes(path);
            parseHeader(data);
            parseMetadata(data);
            parseDatabase(data);
            parseEOF(data);
        } catch (IOException e) { System.out.println("Error parsing RDB File"); }
    }

    private void parseHeader(byte[] data) {
        //No implementation for reading Headers as of now
        int _byte = data[pointer++] & 0xFF;
        while (_byte != 0xFA) _byte = data[pointer++] & 0xFF;
    }

    private void parseMetadata(byte[] data) {
        //No implementation for reading Metadata too
        int _byte = data[pointer++] & 0xFF;
        while (_byte != 0xFE) _byte = data[pointer++] & 0xFF;
    }

    private void parseDatabase(byte[] data) {
        int entries;
        int entriesWithExpiry;
        int _byte;
        //ignore 00 and FB bytes
        pointer += 2;
        entries = data[pointer++] & 0xFF;
        entriesWithExpiry = data[pointer++] & 0xFF;
        for (int i = 0; i < entries; i++) {
            long expiryMilliseconds = Long.MIN_VALUE;
            int expirySeconds = Integer.MIN_VALUE;
            _byte = data[pointer++] & 0xFF;
            if (_byte == 0xFC) {
                expiryMilliseconds = expireMilliseconds(data);
                pointer++; //1-byte flag that describes value's data encoding (always String for now)
            }
            else if (_byte == 0xFD) {
                expirySeconds = expireSeconds(data);
                pointer++; //1-byte flag that describes value's data encoding (always String for now)
            }
            StringBuilder key = new StringBuilder();
            StringBuilder value = new StringBuilder();

            int keySize = data[pointer++] & 0xFF;
            for (int j = 0; j < keySize; j++) {
                key.append((char) (data[pointer++] & 0xFF));
            }
            int valueSize = data[pointer++] & 0xFF;
            for (int k = 0; k < valueSize; k++) {
                value.append((char) (data[pointer++] & 0xFF));
            }

            if (expiryMilliseconds == Long.MIN_VALUE && expirySeconds == Integer.MIN_VALUE) WriteToMemory.writeKeyValue(key.toString(), value.toString());
            else if (expiryMilliseconds == Long.MIN_VALUE) WriteToMemory.writeKeyValue(key.toString(), value.toString(), expirySeconds);
            else WriteToMemory.writeKeyValue(key.toString(), value.toString(), expiryMilliseconds);
        }
    }

    private void parseEOF(byte[] data) {
        //No EOF reading implementation

    }

    private long expireMilliseconds(byte[] data) {
        long expiry = 0;
        for (int i = 0; i < 8; i++) {
            expiry |= (long) (data[pointer++] & 0xFF) << (8 * i);
        }
        return expiry;
    }

    private int expireSeconds(byte[] data) {
        int expiry = 0;
        for (int i = 0; i < 4; i++) {
            expiry |= (data[pointer++] & 0xFF) << (8 * i);
        }
        return expiry;
    }
}

