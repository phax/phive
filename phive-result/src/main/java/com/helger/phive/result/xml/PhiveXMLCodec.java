/*
 * Copyright (C) 2014-2026 Philip Helger (www.helger.com)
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
package com.helger.phive.result.xml;

import java.time.OffsetDateTime;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.helger.annotation.Nonempty;
import com.helger.annotation.concurrent.Immutable;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.base.string.StringHelper;
import com.helger.base.string.StringParser;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.ICommonsList;
import com.helger.datetime.web.PDTWebDateHelper;
import com.helger.phive.api.validity.EExtendedValidity;
import com.helger.phive.result.CPhiveResult;
import com.helger.phive.result.PhiveResultHelper;
import com.helger.phive.result.model.PhiveResult;
import com.helger.phive.result.model.PhiveResultException;
import com.helger.phive.result.model.PhiveResultItem;
import com.helger.phive.result.model.PhiveResultLayer;
import com.helger.phive.result.model.PhiveResultLocation;
import com.helger.phive.result.model.PhiveResultSource;
import com.helger.phive.result.model.PhiveResultSourceDocument;
import com.helger.phive.result.model.PhiveResultVES;
import com.helger.phive.result.model.PhiveResultVESStatus;
import com.helger.xml.microdom.IMicroElement;
import com.helger.xml.microdom.MicroElement;
import com.helger.xml.microdom.util.MicroHelper;

/**
 * Convert a {@link PhiveResult} to XML and back. All elements are in the namespace
 * {@link CPhiveResult#XML_NAMESPACE_URI}; the structure is defined by the XML Schema
 * {@link CPhiveResult#XSD_PATH}. When reading, the child elements are searched in the namespace of
 * the provided element. Reading also understands format version 1.0 (in no namespace), as written
 * by {@link PhiveXMLCodecV1}.
 *
 * @author Philip Helger
 * @since 13.0.0
 */
@Immutable
public final class PhiveXMLCodec
{
  private static final Logger LOGGER = LoggerFactory.getLogger (PhiveXMLCodec.class);
  private static final String NS = CPhiveResult.XML_NAMESPACE_URI;

  private PhiveXMLCodec ()
  {}

  private static void _addIfNotNull (@NonNull final IMicroElement aParent,
                                     @NonNull final String sName,
                                     @Nullable final Object aValue)
  {
    if (aValue != null)
      aParent.addElementNS (NS, sName).addText (String.valueOf (aValue));
  }

  private static void _addIfNotNull (@NonNull final IMicroElement aParent, @Nullable final IMicroElement aChild)
  {
    if (aChild != null)
      aParent.addChild (aChild);
  }

  @Nullable
  public static IMicroElement getAsXML (@Nullable final PhiveResultLocation aLocation,
                                        @NonNull @Nonempty final String sElementName)
  {
    if (aLocation == null)
      return null;
    final IMicroElement ret = new MicroElement (NS, sElementName);
    _addIfNotNull (ret, CPhiveResult.RESOURCE_ID, aLocation.resourceID ());
    _addIfNotNull (ret, CPhiveResult.LINE_NUM, aLocation.lineNumber ());
    _addIfNotNull (ret, CPhiveResult.COLUMN_NUM, aLocation.columnNumber ());
    return ret;
  }

  @Nullable
  public static IMicroElement getAsXML (@Nullable final PhiveResultException aException,
                                        @NonNull @Nonempty final String sElementName)
  {
    if (aException == null)
      return null;
    final IMicroElement ret = new MicroElement (NS, sElementName);
    _addIfNotNull (ret, CPhiveResult.EXCEPTION_CLASS, aException.className ());
    _addIfNotNull (ret, CPhiveResult.EXCEPTION_MESSAGE, aException.message ());
    _addIfNotNull (ret, CPhiveResult.EXCEPTION_STACK_TRACE, aException.stackTrace ());
    return ret;
  }

  @NonNull
  public static IMicroElement getAsXML (@NonNull final PhiveResultItem aItem,
                                        @NonNull @Nonempty final String sElementName)
  {
    ValueEnforcer.notNull (aItem, "Item");
    final IMicroElement ret = new MicroElement (NS, sElementName);
    _addIfNotNull (ret,
                   CPhiveResult.ERROR_DATETIME,
                   aItem.errorDateTime () == null ? null : PDTWebDateHelper.getAsStringXSD (aItem.errorDateTime ()));
    _addIfNotNull (ret, CPhiveResult.ERROR_LEVEL, aItem.errorLevel ());
    _addIfNotNull (ret, CPhiveResult.ERROR_ID, aItem.errorID ());
    _addIfNotNull (ret, CPhiveResult.ERROR_FIELD_NAME, aItem.errorFieldName ());
    _addIfNotNull (ret, getAsXML (aItem.errorLocation (), CPhiveResult.ERROR_LOCATION));
    _addIfNotNull (ret, CPhiveResult.TEST, aItem.test ());
    _addIfNotNull (ret, CPhiveResult.ERROR_TEXT, aItem.errorText ());
    _addIfNotNull (ret, getAsXML (aItem.exception (), CPhiveResult.EXCEPTION));
    return ret;
  }

  @NonNull
  public static IMicroElement getAsXML (@NonNull final PhiveResultSource aSource,
                                        @NonNull @Nonempty final String sElementName)
  {
    ValueEnforcer.notNull (aSource, "Source");
    final IMicroElement ret = new MicroElement (NS, sElementName);
    _addIfNotNull (ret, CPhiveResult.SOURCE_TYPE_ID, aSource.sourceTypeID ());
    _addIfNotNull (ret, CPhiveResult.SYSTEM_ID, aSource.systemID ());
    _addIfNotNull (ret, CPhiveResult.PARTIAL_SOURCE, Boolean.valueOf (aSource.partialSource ()));
    _addIfNotNull (ret, CPhiveResult.PAYLOAD_BASE64, aSource.payloadBase64 ());
    return ret;
  }

  @NonNull
  public static IMicroElement getAsXML (@NonNull final PhiveResultSourceDocument aDoc,
                                        @NonNull @Nonempty final String sElementName)
  {
    ValueEnforcer.notNull (aDoc, "Doc");
    final IMicroElement ret = new MicroElement (NS, sElementName);
    _addIfNotNull (ret, CPhiveResult.FILE_NAME, aDoc.fileName ());
    _addIfNotNull (ret, CPhiveResult.MIME_TYPE, aDoc.mimeType ());
    _addIfNotNull (ret, CPhiveResult.DESCRIPTION, aDoc.description ());
    _addIfNotNull (ret, CPhiveResult.SIZE, Long.valueOf (aDoc.size ()));
    _addIfNotNull (ret, CPhiveResult.SHA256, aDoc.sha256 ());
    return ret;
  }

  @NonNull
  public static IMicroElement getAsXML (@NonNull final PhiveResultVESStatus aStatus,
                                        @NonNull @Nonempty final String sElementName)
  {
    ValueEnforcer.notNull (aStatus, "Status");
    final IMicroElement ret = new MicroElement (NS, sElementName);
    _addIfNotNull (ret,
                   CPhiveResult.STATUS_LAST_MODIFICATION,
                   PDTWebDateHelper.getAsStringXSD (aStatus.lastModification ()));
    _addIfNotNull (ret, CPhiveResult.STATUS_TYPE, aStatus.type ());
    _addIfNotNull (ret,
                   CPhiveResult.STATUS_VALID_FROM,
                   aStatus.validFrom () == null ? null : PDTWebDateHelper.getAsStringXSD (aStatus.validFrom ()));
    _addIfNotNull (ret,
                   CPhiveResult.STATUS_VALID_TO,
                   aStatus.validTo () == null ? null : PDTWebDateHelper.getAsStringXSD (aStatus.validTo ()));
    if (StringHelper.isNotEmpty (aStatus.deprecationReason ()))
      _addIfNotNull (ret, CPhiveResult.STATUS_DEPRECATION_REASON, aStatus.deprecationReason ());
    _addIfNotNull (ret, CPhiveResult.STATUS_REPLACEMENT_VESID, aStatus.replacementVESID ());
    return ret;
  }

  @NonNull
  public static IMicroElement getAsXML (@NonNull final PhiveResultVES aVES,
                                        @NonNull @Nonempty final String sElementName)
  {
    ValueEnforcer.notNull (aVES, "VES");
    final IMicroElement ret = new MicroElement (NS, sElementName);
    _addIfNotNull (ret, CPhiveResult.VESID, aVES.vesID ());
    _addIfNotNull (ret, CPhiveResult.NAME, aVES.name ());
    _addIfNotNull (ret, CPhiveResult.DEPRECATED, Boolean.valueOf (aVES.deprecated ()));
    ret.addChild (getAsXML (aVES.status (), CPhiveResult.STATUS));
    return ret;
  }

  @NonNull
  public static IMicroElement getAsXML (@NonNull final PhiveResultLayer aLayer,
                                        @NonNull @Nonempty final String sElementName)
  {
    ValueEnforcer.notNull (aLayer, "Layer");
    final IMicroElement ret = new MicroElement (NS, sElementName);
    _addIfNotNull (ret, CPhiveResult.VALIDITY, aLayer.validity ().getID ());
    _addIfNotNull (ret, CPhiveResult.ARTIFACT_TYPE, aLayer.artifactType ());
    _addIfNotNull (ret, CPhiveResult.ARTIFACT_PATH_TYPE, aLayer.artifactPathType ());
    _addIfNotNull (ret, CPhiveResult.ARTIFACT_PATH, aLayer.artifactPath ());
    for (final PhiveResultItem aItem : aLayer.items ())
      ret.addChild (getAsXML (aItem, CPhiveResult.XML_ITEM));
    _addIfNotNull (ret, CPhiveResult.DURATION_MS, Long.valueOf (aLayer.durationMS ()));
    return ret;
  }

  /**
   * Add all fields of the result as child elements to the provided element. Note: only an element
   * named {@link CPhiveResult#XML_ROOT_ELEMENT} in the namespace
   * {@link CPhiveResult#XML_NAMESPACE_URI} is valid according to the XML Schema.
   *
   * @param aTarget
   *        The element to add to. May not be <code>null</code>.
   * @param aResult
   *        The result to add. May not be <code>null</code>.
   */
  public static void applyTo (@NonNull final IMicroElement aTarget, @NonNull final PhiveResult aResult)
  {
    ValueEnforcer.notNull (aTarget, "Target");
    ValueEnforcer.notNull (aResult, "Result");

    _addIfNotNull (aTarget, CPhiveResult.FORMAT_VERSION_NAME, aResult.formatVersion ());
    _addIfNotNull (aTarget,
                   CPhiveResult.VALIDATION_DATETIME,
                   aResult.validationDateTime () == null ? null
                                                         : PDTWebDateHelper.getAsStringXSD (aResult.validationDateTime ()));
    if (aResult.validationSource () != null)
      aTarget.addChild (getAsXML (aResult.validationSource (), CPhiveResult.VALIDATION_SOURCE));
    if (aResult.sourceDocument () != null)
      aTarget.addChild (getAsXML (aResult.sourceDocument (), CPhiveResult.SOURCE_DOCUMENT));
    if (aResult.ves () != null)
      aTarget.addChild (getAsXML (aResult.ves (), CPhiveResult.VES));
    _addIfNotNull (aTarget, CPhiveResult.VALIDITY, aResult.validity ().getID ());
    _addIfNotNull (aTarget, CPhiveResult.SUCCESS, Boolean.valueOf (aResult.success ()));
    _addIfNotNull (aTarget, CPhiveResult.INTERRUPTED, Boolean.valueOf (aResult.interrupted ()));
    _addIfNotNull (aTarget, CPhiveResult.MOST_SEVERE_ERROR_LEVEL, aResult.mostSevereErrorLevel ());
    for (final PhiveResultLayer aLayer : aResult.results ())
      aTarget.addChild (getAsXML (aLayer, CPhiveResult.XML_RESULT));
    _addIfNotNull (aTarget, CPhiveResult.DURATION_MS, aResult.durationMS ());
  }

  /**
   * @param aResult
   *        The result to convert. May not be <code>null</code>.
   * @return A new element named {@link CPhiveResult#XML_ROOT_ELEMENT} in the namespace
   *         {@link CPhiveResult#XML_NAMESPACE_URI}. Never <code>null</code>.
   */
  @NonNull
  public static IMicroElement getAsXML (@NonNull final PhiveResult aResult)
  {
    final IMicroElement ret = new MicroElement (NS, CPhiveResult.XML_ROOT_ELEMENT);
    applyTo (ret, aResult);
    return ret;
  }

  @Nullable
  private static IMicroElement _getChild (@NonNull final IMicroElement aParent, @NonNull final String sName)
  {
    final String sNamespaceURI = aParent.getNamespaceURI ();
    return StringHelper.isEmpty (sNamespaceURI) ? aParent.getFirstChildElement (sName)
                                                : aParent.getFirstChildElement (sNamespaceURI, sName);
  }

  @NonNull
  private static ICommonsList <IMicroElement> _getChildren (@NonNull final IMicroElement aParent,
                                                            @NonNull final String sName)
  {
    final String sNamespaceURI = aParent.getNamespaceURI ();
    return StringHelper.isEmpty (sNamespaceURI) ? aParent.getAllChildElements (sName)
                                                : aParent.getAllChildElements (sNamespaceURI, sName);
  }

  @Nullable
  private static String _getText (@NonNull final IMicroElement aParent, @NonNull final String sName)
  {
    final String sNamespaceURI = aParent.getNamespaceURI ();
    return StringHelper.isEmpty (sNamespaceURI) ? MicroHelper.getChildTextContentTrimmed (aParent, sName)
                                                : MicroHelper.getChildTextContentTrimmed (aParent,
                                                                                          sNamespaceURI,
                                                                                          sName);
  }

  @Nullable
  private static String _getTextUntrimmed (@NonNull final IMicroElement aParent, @NonNull final String sName)
  {
    final String sNamespaceURI = aParent.getNamespaceURI ();
    return StringHelper.isEmpty (sNamespaceURI) ? MicroHelper.getChildTextContent (aParent, sName)
                                                : MicroHelper.getChildTextContent (aParent, sNamespaceURI, sName);
  }

  @Nullable
  private static Integer _getInt (@NonNull final IMicroElement aParent, @NonNull final String sName)
  {
    final String s = _getText (aParent, sName);
    return s == null ? null : StringParser.parseIntObj (s);
  }

  private static boolean _getBoolean (@NonNull final IMicroElement aParent,
                                      @NonNull final String sName,
                                      final boolean bDefault)
  {
    return StringParser.parseBool (_getText (aParent, sName), bDefault);
  }

  private static long _getLong (@NonNull final IMicroElement aParent, @NonNull final String sName, final long nDefault)
  {
    return StringParser.parseLong (_getText (aParent, sName), nDefault);
  }

  @Nullable
  public static PhiveResultLocation readLocation (@Nullable final IMicroElement aObj)
  {
    if (aObj == null)
      return null;
    final PhiveResultLocation ret = new PhiveResultLocation (_getText (aObj, CPhiveResult.RESOURCE_ID),
                                                             _getInt (aObj, CPhiveResult.LINE_NUM),
                                                             _getInt (aObj, CPhiveResult.COLUMN_NUM));
    if (ret.resourceID () == null && ret.lineNumber () == null && ret.columnNumber () == null)
      return null;
    return ret;
  }

  @Nullable
  public static PhiveResultException readException (@Nullable final IMicroElement aObj)
  {
    if (aObj == null)
      return null;
    final String sClassName = _getText (aObj, CPhiveResult.EXCEPTION_CLASS);
    if (sClassName == null)
      return null;
    final String sStackTrace = _getText (aObj, CPhiveResult.EXCEPTION_STACK_TRACE);
    return new PhiveResultException (sClassName,
                                     _getText (aObj, CPhiveResult.EXCEPTION_MESSAGE),
                                     sStackTrace == null ? "" : sStackTrace);
  }

  @NonNull
  public static PhiveResultItem readItem (@NonNull final IMicroElement aObj)
  {
    ValueEnforcer.notNull (aObj, "Obj");
    PhiveResultLocation aLocation = readLocation (_getChild (aObj, CPhiveResult.ERROR_LOCATION));
    if (aLocation == null)
    {
      // Format version 1.0
      aLocation = readLocation (_getChild (aObj, CPhiveResult.V1_ERROR_LOCATION));
    }
    return new PhiveResultItem (PDTWebDateHelper.getLocalDateTimeFromXSD (_getText (aObj, CPhiveResult.ERROR_DATETIME)),
                                _getText (aObj, CPhiveResult.ERROR_LEVEL),
                                _getText (aObj, CPhiveResult.ERROR_ID),
                                _getText (aObj, CPhiveResult.ERROR_FIELD_NAME),
                                aLocation,
                                // The test is taken as is, like in JSON
                                _getTextUntrimmed (aObj, CPhiveResult.TEST),
                                _getText (aObj, CPhiveResult.ERROR_TEXT),
                                readException (_getChild (aObj, CPhiveResult.EXCEPTION)));
  }

  @Nullable
  public static PhiveResultSource readSource (@Nullable final IMicroElement aObj)
  {
    if (aObj == null)
      return null;
    final String sSourceTypeID = _getText (aObj, CPhiveResult.SOURCE_TYPE_ID);
    if (sSourceTypeID == null)
      return null;
    return new PhiveResultSource (sSourceTypeID,
                                  _getText (aObj, CPhiveResult.SYSTEM_ID),
                                  _getBoolean (aObj, CPhiveResult.PARTIAL_SOURCE, false),
                                  _getText (aObj, CPhiveResult.PAYLOAD_BASE64));
  }

  @Nullable
  public static PhiveResultSourceDocument readSourceDocument (@Nullable final IMicroElement aObj)
  {
    if (aObj == null)
      return null;
    final String sMimeType = _getText (aObj, CPhiveResult.MIME_TYPE);
    final String sSha256 = _getText (aObj, CPhiveResult.SHA256);
    final long nSize = _getLong (aObj, CPhiveResult.SIZE, -1);
    if (sMimeType == null || sSha256 == null || nSize < 0)
      return null;
    return new PhiveResultSourceDocument (_getText (aObj, CPhiveResult.FILE_NAME),
                                          sMimeType,
                                          _getText (aObj, CPhiveResult.DESCRIPTION),
                                          nSize,
                                          sSha256);
  }

  @Nullable
  public static PhiveResultVES readVES (@Nullable final IMicroElement aObj)
  {
    if (aObj == null)
      return null;
    final String sVESID = _getText (aObj, CPhiveResult.VESID);
    final String sName = _getText (aObj, CPhiveResult.NAME);
    final IMicroElement aStatusObj = _getChild (aObj, CPhiveResult.STATUS);
    if (sVESID == null || sName == null || aStatusObj == null)
      return null;
    final OffsetDateTime aLastModification = PDTWebDateHelper.getOffsetDateTimeFromXSD (_getText (aStatusObj,
                                                                                                  CPhiveResult.STATUS_LAST_MODIFICATION));
    final String sType = _getText (aStatusObj, CPhiveResult.STATUS_TYPE);
    if (aLastModification == null || sType == null)
      return null;
    final PhiveResultVESStatus aStatus = new PhiveResultVESStatus (aLastModification,
                                                                   sType,
                                                                   PDTWebDateHelper.getOffsetDateTimeFromXSD (_getText (aStatusObj,
                                                                                                                        CPhiveResult.STATUS_VALID_FROM)),
                                                                   PDTWebDateHelper.getOffsetDateTimeFromXSD (_getText (aStatusObj,
                                                                                                                        CPhiveResult.STATUS_VALID_TO)),
                                                                   _getText (aStatusObj,
                                                                             CPhiveResult.STATUS_DEPRECATION_REASON),
                                                                   _getText (aStatusObj,
                                                                             CPhiveResult.STATUS_REPLACEMENT_VESID));
    return new PhiveResultVES (sVESID, sName, _getBoolean (aObj, CPhiveResult.DEPRECATED, false), aStatus);
  }

  @Nullable
  public static PhiveResultLayer readLayer (@NonNull final IMicroElement aObj)
  {
    ValueEnforcer.notNull (aObj, "Obj");
    EExtendedValidity eValidity = EExtendedValidity.getFromIDOrNull (_getText (aObj, CPhiveResult.VALIDITY));
    if (eValidity == null)
    {
      // Fallback for data created before phive 12.0.0, where a layer has no validity
      eValidity = PhiveResultHelper.getV1ValidityFromSuccessValue (_getText (aObj, CPhiveResult.SUCCESS));
    }
    final String sArtifactType = _getText (aObj, CPhiveResult.ARTIFACT_TYPE);
    final String sArtifactPath = _getText (aObj, CPhiveResult.ARTIFACT_PATH);
    if (eValidity == null || sArtifactType == null || sArtifactPath == null)
    {
      LOGGER.warn ("A validation layer without validity, artefact type or artefact path is ignored");
      return null;
    }
    final ICommonsList <PhiveResultItem> aItems = new CommonsArrayList <> ();
    for (final IMicroElement aItem : _getChildren (aObj, CPhiveResult.XML_ITEM))
      aItems.add (readItem (aItem));
    return new PhiveResultLayer (eValidity,
                                 sArtifactType,
                                 _getText (aObj, CPhiveResult.ARTIFACT_PATH_TYPE),
                                 sArtifactPath,
                                 aItems,
                                 Math.max (0, _getLong (aObj, CPhiveResult.DURATION_MS, 0)));
  }

  /**
   * Read a result from XML. The child elements are searched in the namespace of the provided
   * element.
   *
   * @param aElement
   *        The element to read. May be <code>null</code>.
   * @return <code>null</code> if the element is <code>null</code>.
   */
  @Nullable
  public static PhiveResult read (@Nullable final IMicroElement aElement)
  {
    if (aElement == null)
      return null;

    // No format version means format version 1.0
    final String sFormatVersionText = _getText (aElement, CPhiveResult.FORMAT_VERSION_NAME);
    final String sFormatVersion = sFormatVersionText != null ? sFormatVersionText : CPhiveResult.FORMAT_VERSION_V1;
    if (!CPhiveResult.FORMAT_VERSION.equals (sFormatVersion) && !CPhiveResult.FORMAT_VERSION_V1.equals (sFormatVersion))
      LOGGER.warn ("Reading validation results with the format version '" +
                   sFormatVersion +
                   "' - only '" +
                   CPhiveResult.FORMAT_VERSION_V1 +
                   "' and '" +
                   CPhiveResult.FORMAT_VERSION +
                   "' are fully supported");

    final ICommonsList <PhiveResultLayer> aLayers = new CommonsArrayList <> ();
    for (final IMicroElement aResult : _getChildren (aElement, CPhiveResult.XML_RESULT))
    {
      final PhiveResultLayer aLayer = readLayer (aResult);
      if (aLayer != null)
        aLayers.add (aLayer);
    }

    final boolean bSuccess = _getBoolean (aElement, CPhiveResult.SUCCESS, false);
    EExtendedValidity eValidity = EExtendedValidity.getFromIDOrNull (_getText (aElement, CPhiveResult.VALIDITY));
    if (eValidity == null)
      eValidity = bSuccess ? EExtendedValidity.VALID : EExtendedValidity.INVALID;
    final long nDurationMS = _getLong (aElement, CPhiveResult.DURATION_MS, -1);

    return new PhiveResult (sFormatVersion,
                            PDTWebDateHelper.getOffsetDateTimeFromXSD (_getText (aElement,
                                                                                 CPhiveResult.VALIDATION_DATETIME)),
                            readSource (_getChild (aElement, CPhiveResult.VALIDATION_SOURCE)),
                            readSourceDocument (_getChild (aElement, CPhiveResult.SOURCE_DOCUMENT)),
                            readVES (_getChild (aElement, CPhiveResult.VES)),
                            eValidity,
                            bSuccess,
                            _getBoolean (aElement, CPhiveResult.INTERRUPTED, false),
                            _getText (aElement, CPhiveResult.MOST_SEVERE_ERROR_LEVEL),
                            aLayers,
                            nDurationMS >= 0 ? Long.valueOf (nDurationMS) : null);
  }
}
