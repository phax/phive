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
package com.helger.phive.binary.impl;

import java.util.Map;

import org.jspecify.annotations.NonNull;

import com.helger.annotation.concurrent.NotThreadSafe;
import com.helger.base.array.ArrayHelper;
import com.helger.base.charset.EUnicodeBOM;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.CommonsHashMap;
import com.helger.collection.commons.ICommonsList;
import com.helger.mime.CMimeType;
import com.helger.phive.binary.AbstractFileFormatDescriptor;
import com.helger.phive.binary.EPhiveContentValidationMode;
import com.helger.phive.binary.IPhiveContentValidator;
import com.helger.phive.binary.validator.LeadingBytesContentValidator;
import com.helger.phive.binary.validator.XMLContentValidator;

/**
 * File format descriptor for XML documents.
 * <p>
 * The {@link EPhiveContentValidationMode#LEADING_BYTES} check only accepts documents that start
 * with an XML declaration (<code>&lt;?xml</code>), optionally after a byte order mark, in any of
 * the encodings listed in appendix F of the XML specification. The XML declaration is optional, so
 * a well-formed XML document without it (or with leading whitespace or a comment) is rejected. This
 * cannot be decided from the leading bytes without heuristics.
 * <p>
 * The {@link EPhiveContentValidationMode#FULL_PARSE} check parses the document with a secure SAX
 * parser and accepts every well-formed XML document, with or without an XML declaration.
 *
 * @author Philip Helger
 */
@NotThreadSafe
public class FileFormatDescriptorXML extends AbstractFileFormatDescriptor
{
  public static final String NAME = "XML";
  private static final ICommonsList <byte []> PREFIXES = new CommonsArrayList <> (8 * EUnicodeBOM.values ().length);
  static
  {
    // Add all XML mime types: as the combination of all BOMs and all character
    // encodings as determined by
    // http://www.w3.org/TR/REC-xml/#sec-guessing
    final ICommonsList <byte []> aXMLStuff = new CommonsArrayList <> ();
    // UCS4
    aXMLStuff.add (new byte [] { 0x3c, 0x00, 0x00, 0x00, 0x3f, 0x00, 0x00, 0x00 });
    aXMLStuff.add (new byte [] { 0x00, 0x3c, 0x00, 0x00, 0x00, 0x3f, 0x00, 0x00 });
    aXMLStuff.add (new byte [] { 0x00, 0x00, 0x3c, 0x00, 0x00, 0x00, 0x3f, 0x00 });
    aXMLStuff.add (new byte [] { 0x00, 0x00, 0x00, 0x3c, 0x00, 0x00, 0x00, 0x3f });
    // UTF-16
    aXMLStuff.add (new byte [] { 0x00, 0x3c, 0x00, 0x3f });
    aXMLStuff.add (new byte [] { 0x3c, 0x00, 0x3f, 0x00 });
    // ISO-8859-1/UTF-8/ASCII etc.
    aXMLStuff.add (new byte [] { 0x3c, 0x3f, 0x78, 0x6d });
    // EBCDIC
    aXMLStuff.add (new byte [] { 0x4c, 0x6f, (byte) 0xa7, (byte) 0x94 });

    // Remember all types without the BOM
    PREFIXES.addAll (aXMLStuff);

    // Remember all types with each BOM
    for (final EUnicodeBOM eBOM : EUnicodeBOM.values ())
      for (final byte [] aXML : aXMLStuff)
      {
        final byte [] aData = ArrayHelper.getConcatenated (eBOM.getAllBytes (), aXML);
        PREFIXES.add (aData);
      }
  }

  @NonNull
  private static Map <EPhiveContentValidationMode, IPhiveContentValidator> _getContentValidators ()
  {
    final Map <EPhiveContentValidationMode, IPhiveContentValidator> ret = new CommonsHashMap <> ();
    ret.put (EPhiveContentValidationMode.LEADING_BYTES, new LeadingBytesContentValidator (PREFIXES));
    ret.put (EPhiveContentValidationMode.FULL_PARSE, new XMLContentValidator ());
    return ret;
  }

  public FileFormatDescriptorXML ()
  {
    super (NAME,
           NAME,
           new CommonsArrayList <> ("xml"),
           new CommonsArrayList <> (CMimeType.APPLICATION_XML.getAsString (), CMimeType.TEXT_XML.getAsString ()),
           _getContentValidators ());
  }
}
