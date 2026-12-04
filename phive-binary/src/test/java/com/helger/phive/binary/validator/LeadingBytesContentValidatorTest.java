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

import static com.helger.phive.binary.mock.MockBinaryContent.ascii;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.io.InputStream;

import org.jspecify.annotations.NonNull;
import org.junit.Test;

import com.helger.base.io.iface.IHasInputStream;
import com.helger.base.io.nonblocking.NonBlockingByteArrayInputStream;

/**
 * Test class for class {@link LeadingBytesContentValidator}.
 *
 * @author Philip Helger
 */
public final class LeadingBytesContentValidatorTest
{
  /**
   * An input stream provider that fails if more than the allowed number of bytes is read.
   */
  private static final class LimitedContent implements IHasInputStream
  {
    private final byte [] m_aData;
    private final int m_nAllowedBytes;

    LimitedContent (@NonNull final byte [] aData, final int nAllowedBytes)
    {
      m_aData = aData;
      m_nAllowedBytes = nAllowedBytes;
    }

    @NonNull
    public InputStream getInputStream ()
    {
      return new NonBlockingByteArrayInputStream (m_aData)
      {
        private int m_nRead = 0;

        @Override
        public int read (final byte [] aBuf, final int nOfs, final int nLen)
        {
          final int ret = super.read (aBuf, nOfs, nLen);
          if (ret > 0)
            m_nRead += ret;
          if (m_nRead > m_nAllowedBytes)
            throw new IllegalStateException ("Read " + m_nRead + " bytes, only " + m_nAllowedBytes + " allowed");
          return ret;
        }
      };
    }

    public boolean isReadMultiple ()
    {
      return true;
    }
  }

  @Test
  public void testBasic ()
  {
    final LeadingBytesContentValidator aCV = new LeadingBytesContentValidator (ascii ("AB"), ascii ("XYZ"));
    assertEquals (3, aCV.getMaxSignatureLength ());
    assertEquals (2, aCV.getAllSignatures ().size ());
    assertTrue (aCV.isValidContent (ascii ("AB")));
    assertTrue (aCV.isValidContent (ascii ("ABC")));
    assertTrue (aCV.isValidContent (ascii ("XYZ...")));
    assertFalse (aCV.isValidContent (ascii ("XY")));
    assertFalse (aCV.isValidContent (ascii ("BA")));
    assertFalse (aCV.isValidContent (new byte [0]));
  }

  @Test
  public void testSignaturesAreCopied ()
  {
    final byte [] aSignature = ascii ("AB");
    final LeadingBytesContentValidator aCV = new LeadingBytesContentValidator (aSignature);
    aSignature[0] = 'X';
    assertTrue (aCV.isValidContent (ascii ("AB")));
    aCV.getAllSignatures ().getFirstOrNull ()[0] = 'X';
    assertTrue (aCV.isValidContent (ascii ("AB")));
  }

  @Test
  public void testStreamReadsOnlyTheSignatureLength () throws IOException
  {
    final LeadingBytesContentValidator aCV = new LeadingBytesContentValidator (ascii ("AB"), ascii ("XYZ"));
    final byte [] aBig = new byte [1024 * 1024];
    aBig[0] = 'X';
    aBig[1] = 'Y';
    aBig[2] = 'Z';
    assertTrue (aCV.isValidContent (new LimitedContent (aBig, 3)));
    assertFalse (aCV.isValidContent (new LimitedContent (new byte [1024], 3)));
    // Shorter than the longest signature
    assertTrue (aCV.isValidContent (new LimitedContent (ascii ("AB"), 3)));
    // No stream
    assertFalse (aCV.isValidContent (new IHasInputStream ()
    {
      public InputStream getInputStream ()
      {
        return null;
      }

      public boolean isReadMultiple ()
      {
        return true;
      }
    }));
  }

  @Test (expected = IllegalArgumentException.class)
  public void testNoSignature ()
  {
    new LeadingBytesContentValidator ();
  }

  @Test (expected = IllegalArgumentException.class)
  public void testEmptySignature ()
  {
    new LeadingBytesContentValidator (new byte [0]);
  }
}
