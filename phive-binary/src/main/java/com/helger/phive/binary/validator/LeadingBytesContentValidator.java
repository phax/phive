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

import org.jspecify.annotations.NonNull;

import com.helger.annotation.Nonempty;
import com.helger.annotation.Nonnegative;
import com.helger.annotation.concurrent.Immutable;
import com.helger.annotation.style.ReturnsMutableCopy;
import com.helger.base.array.ArrayHelper;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.base.io.iface.IHasInputStream;
import com.helger.base.tostring.ToStringGenerator;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.ICommonsList;
import com.helger.phive.binary.EPhiveContentValidationMode;
import com.helger.phive.binary.IPhiveContentValidator;

/**
 * A content validator for {@link EPhiveContentValidationMode#LEADING_BYTES}: the content is valid
 * if it starts with at least one of the provided signatures. When reading from a stream, only as
 * many bytes as the longest signature are read.
 *
 * @author Philip Helger
 * @since 13.0.2
 */
@Immutable
public class LeadingBytesContentValidator implements IPhiveContentValidator
{
  private final ICommonsList <byte []> m_aSignatures;
  private final int m_nMaxSignatureLength;

  /**
   * Constructor
   *
   * @param aSignatures
   *        The alternative signatures, each must be non-empty. May neither be <code>null</code> nor
   *        empty.
   */
  public LeadingBytesContentValidator (@NonNull @Nonempty final byte []... aSignatures)
  {
    this (new CommonsArrayList <> (aSignatures));
  }

  /**
   * Constructor
   *
   * @param aSignatures
   *        The alternative signatures, each must be non-empty. May neither be <code>null</code> nor
   *        empty.
   */
  public LeadingBytesContentValidator (@NonNull @Nonempty final Iterable <byte []> aSignatures)
  {
    ValueEnforcer.notNull (aSignatures, "Signatures");
    final ICommonsList <byte []> aList = new CommonsArrayList <> ();
    int nMaxLength = 0;
    for (final byte [] aSignature : aSignatures)
    {
      ValueEnforcer.notEmpty (aSignature, "Signature");
      // Copy, so that the caller cannot modify it
      aList.add (aSignature.clone ());
      nMaxLength = Math.max (nMaxLength, aSignature.length);
    }
    ValueEnforcer.notEmpty (aList, "Signatures");
    m_aSignatures = aList;
    m_nMaxSignatureLength = nMaxLength;
  }

  /**
   * @return A copy of all signatures. Neither <code>null</code> nor empty.
   */
  @NonNull
  @Nonempty
  @ReturnsMutableCopy
  public final ICommonsList <byte []> getAllSignatures ()
  {
    return m_aSignatures.getAllMapped (byte []::clone);
  }

  /**
   * @return The length of the longest signature - the number of bytes read from a stream.
   */
  @Nonnegative
  public final int getMaxSignatureLength ()
  {
    return m_nMaxSignatureLength;
  }

  public boolean isValidContent (@NonNull final byte [] aData)
  {
    ValueEnforcer.notNull (aData, "Data");
    for (final byte [] aSignature : m_aSignatures)
      if (ArrayHelper.startsWith (aData, aSignature))
        return true;
    return false;
  }

  @Override
  public boolean isValidContent (@NonNull final IHasInputStream aContent)
  {
    ValueEnforcer.notNull (aContent, "Content");
    try (final InputStream aIS = aContent.getInputStream ())
    {
      if (aIS == null)
        return false;
      return isValidContent (aIS.readNBytes (m_nMaxSignatureLength));
    }
    catch (final IOException ex)
    {
      return false;
    }
  }

  @Override
  public String toString ()
  {
    return new ToStringGenerator (null).append ("SignatureCount", m_aSignatures.size ())
                                       .append ("MaxSignatureLength", m_nMaxSignatureLength)
                                       .getToString ();
  }
}
