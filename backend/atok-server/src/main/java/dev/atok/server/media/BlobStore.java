package dev.atok.server.media;

import java.io.IOException;
import java.io.InputStream;

/** Object storage. PoC: local disk. Production: institutional S3 interface, or SeaweedFS on top of NAS/SAN. */
public interface BlobStore {

    void put(String key, InputStream data) throws IOException;

    InputStream get(String key) throws IOException;
}
