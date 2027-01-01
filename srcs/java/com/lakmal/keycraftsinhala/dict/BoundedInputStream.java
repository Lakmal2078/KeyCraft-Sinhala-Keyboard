package com.lakmal.keycraftsinhala.dict;

import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;

/**
 * InputStream wrapper enforcing a strict upper bound on raw bytes read from an
 * untrusted stream (e.g., before passing a network stream to GZIPInputStream).
 */
final class BoundedInputStream extends FilterInputStream
{
  private final long _maxBytes;
  private long _bytesRead;

  BoundedInputStream(InputStream in, long maxBytes)
  {
    super(in);
    if (maxBytes < 0)
      throw new IllegalArgumentException("maxBytes must not be negative");
    _maxBytes = maxBytes;
  }

  @Override
  public int read() throws IOException
  {
    int b = super.read();
    if (b != -1)
    {
      if (_bytesRead >= _maxBytes)
        throw new IOException("Compressed dictionary stream exceeds maximum size of "
            + _maxBytes + " bytes");
      _bytesRead++;
    }
    return b;
  }

  @Override
  public int read(byte[] b, int off, int len) throws IOException
  {
    if (len == 0)
      return 0;
    long remaining = _maxBytes - _bytesRead;
    // Allow reading up to remaining + 1 bytes so we detect overflow promptly without buffering extra data.
    int toRead = (remaining < Integer.MAX_VALUE)
        ? (int) Math.min(len, remaining + 1)
        : len;
    int n = super.read(b, off, toRead);
    if (n > 0)
    {
      if (n > _maxBytes - _bytesRead)
        throw new IOException("Compressed dictionary stream exceeds maximum size of "
            + _maxBytes + " bytes");
      _bytesRead += n;
    }
    return n;
  }
}
