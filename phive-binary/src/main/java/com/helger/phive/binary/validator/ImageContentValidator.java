/*
 * Copyright (C) 2024-2026 Philip Helger (www.helger.com)
 * philip[at]helger[dot]com
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *         http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.helger.phive.binary.validator;

import java.io.IOException;
import java.io.InputStream;
import java.util.Iterator;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.MemoryCacheImageInputStream;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import com.helger.annotation.Nonempty;
import com.helger.annotation.Nonnegative;
import com.helger.annotation.concurrent.Immutable;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.base.io.iface.IHasInputStream;
import com.helger.base.io.nonblocking.NonBlockingByteArrayInputStream;
import com.helger.base.tostring.ToStringGenerator;
import com.helger.phive.binary.EPhiveContentValidationMode;
import com.helger.phive.binary.IPhiveContentValidator;

/**
 * A content validator for {@link EPhiveContentValidationMode#FULL_PARSE} of raster images, based on
 * the image readers of the JDK (<code>javax.imageio</code>): the content is valid if the image
 * reader for the format accepts it and decodes all of its images without an error. To refuse
 * decompression bombs, an image with more pixels than the configured maximum is invalid, and is
 * refused before it is decoded.
 * <p>
 * This needs the JDK module <code>java.desktop</code> at the time of validation only - creating an
 * instance does not touch <code>javax.imageio</code>, so that the file format registry also works
 * on a runtime without that module. An image format without a reader in the JDK is never valid.
 *
 * @author Philip Helger
 * @since 13.0.2
 */
@Immutable
public class ImageContentValidator implements IPhiveContentValidator
{
  /** The default maximum number of pixels of a single image (100 megapixels) */
  public static final long DEFAULT_MAX_PIXELS = 100_000_000L;
  /** The maximum number of images in a single file (e.g. TIFF pages or GIF frames) */
  public static final int MAX_IMAGE_COUNT = 10_000;

  private final String m_sFormatName;
  private final long m_nMaxPixels;

  /**
   * Constructor with the default maximum number of pixels.
   *
   * @param sFormatName
   *        The image format name as used by <code>javax.imageio</code>, e.g. <code>png</code>,
   *        <code>jpeg</code>, <code>gif</code> or <code>tiff</code>. May neither be
   *        <code>null</code> nor empty.
   */
  public ImageContentValidator (@NonNull @Nonempty final String sFormatName)
  {
    this (sFormatName, DEFAULT_MAX_PIXELS);
  }

  /**
   * Constructor
   *
   * @param sFormatName
   *        The image format name as used by <code>javax.imageio</code>. May neither be
   *        <code>null</code> nor empty.
   * @param nMaxPixels
   *        The maximum number of pixels (width times height) of a single image. Must be &gt; 0.
   */
  public ImageContentValidator (@NonNull @Nonempty final String sFormatName, @Nonnegative final long nMaxPixels)
  {
    ValueEnforcer.notEmpty (sFormatName, "FormatName");
    ValueEnforcer.isGT0 (nMaxPixels, "MaxPixels");
    m_sFormatName = sFormatName;
    m_nMaxPixels = nMaxPixels;
  }

  private boolean _isValid (@Nullable final InputStream aIS)
  {
    if (aIS == null)
      return false;
    // Memory cache - no temporary files
    try (final InputStream aRealIS = aIS; final ImageInputStream aIIS = new MemoryCacheImageInputStream (aRealIS))
    {
      final Iterator <ImageReader> aReaders = ImageIO.getImageReadersByFormatName (m_sFormatName);
      if (!aReaders.hasNext ())
        return false;
      final ImageReader aReader = aReaders.next ();
      try
      {
        // Fail fast on a different format - checks the signature without consuming it
        if (!aReader.getOriginatingProvider ().canDecodeInput (aIIS))
          return false;

        aReader.setInput (aIIS, false, true);
        final int nImageCount = aReader.getNumImages (true);
        if (nImageCount < 1 || nImageCount > MAX_IMAGE_COUNT)
          return false;
        for (int i = 0; i < nImageCount; ++i)
        {
          // Read from the header, before anything is decoded
          final long nPixels = (long) aReader.getWidth (i) * aReader.getHeight (i);
          if (nPixels <= 0 || nPixels > m_nMaxPixels)
            return false;
          aReader.read (i);
        }
        return true;
      }
      finally
      {
        aReader.dispose ();
      }
    }
    catch (final IOException | RuntimeException ex)
    {
      // Corrupt image data makes the JDK readers throw all kinds of runtime exceptions
      return false;
    }
  }

  /**
   * @return The image format name as used by <code>javax.imageio</code>. Neither <code>null</code>
   *         nor empty.
   */
  @NonNull
  @Nonempty
  public final String getFormatName ()
  {
    return m_sFormatName;
  }

  /**
   * @return The maximum number of pixels of a single image. Always &gt; 0.
   */
  @Nonnegative
  public final long getMaxPixels ()
  {
    return m_nMaxPixels;
  }

  public boolean isValidContent (@NonNull final byte [] aData)
  {
    ValueEnforcer.notNull (aData, "Data");
    return _isValid (new NonBlockingByteArrayInputStream (aData));
  }

  @Override
  public boolean isValidContent (@NonNull final IHasInputStream aContent)
  {
    ValueEnforcer.notNull (aContent, "Content");
    return _isValid (aContent.getBufferedInputStream ());
  }

  @Override
  public String toString ()
  {
    return new ToStringGenerator (null).append ("FormatName", m_sFormatName)
                                       .append ("MaxPixels", m_nMaxPixels)
                                       .getToString ();
  }
}
