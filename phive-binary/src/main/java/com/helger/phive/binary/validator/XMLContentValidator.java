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

import javax.xml.parsers.ParserConfigurationException;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.xml.sax.SAXException;
import org.xml.sax.helpers.DefaultHandler;

import com.helger.annotation.concurrent.Immutable;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.base.io.iface.IHasInputStream;
import com.helger.base.io.nonblocking.NonBlockingByteArrayInputStream;
import com.helger.base.tostring.ToStringGenerator;
import com.helger.phive.binary.EPhiveContentValidationMode;
import com.helger.phive.binary.IPhiveContentValidator;

/**
 * A content validator for {@link EPhiveContentValidationMode#FULL_PARSE} of XML: the content is
 * valid if it is a well-formed XML document. It is parsed with a secure SAX parser that never reads
 * an external DTD or an external entity, and it is not validated against a DTD or schema. Contrary
 * to the leading bytes check, a document without an XML declaration is valid.
 *
 * @author Philip Helger
 * @since 13.0.2
 */
@Immutable
public class XMLContentValidator implements IPhiveContentValidator
{
  public XMLContentValidator ()
  {}

  private static boolean _isValid (@Nullable final InputStream aIS)
  {
    if (aIS == null)
      return false;
    try (final InputStream aRealIS = aIS)
    {
      SecureSAXParserHelper.parse (aRealIS, new DefaultHandler ());
      return true;
    }
    catch (final IOException | SAXException | ParserConfigurationException ex)
    {
      return false;
    }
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
    return new ToStringGenerator (null).getToString ();
  }
}
