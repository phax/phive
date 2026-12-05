/*
 * Copyright (C) 2026 Philip Helger (www.helger.com)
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
package com.helger.phive.result.html;

import java.nio.charset.StandardCharsets;
import java.util.Locale;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import com.helger.annotation.concurrent.NotThreadSafe;
import com.helger.base.array.ArrayHelper;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.base.string.StringHelper;
import com.helger.base.string.StringImplode;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.ICommonsList;
import com.helger.phive.api.CPhiveVersion;
import com.helger.phive.api.executorset.IValidationExecutorSet;
import com.helger.phive.api.result.ValidationResultList;
import com.helger.phive.api.result.ValidationSourceDocument;
import com.helger.phive.api.result.label.EPhiveResultLabel;
import com.helger.phive.api.result.report.AbstractPhiveReportSettings;
import com.helger.phive.api.result.report.PhiveReportLayer;
import com.helger.phive.api.result.report.PhiveReportModel;
import com.helger.phive.api.result.report.PhiveReportRow;
import com.helger.phive.api.result.report.PhiveReportSummary;
import com.helger.xml.microdom.IMicroDocument;
import com.helger.xml.microdom.IMicroElement;
import com.helger.xml.microdom.IMicroNode;
import com.helger.xml.microdom.MicroContainer;
import com.helger.xml.microdom.MicroDocument;
import com.helger.xml.microdom.MicroDocumentType;
import com.helger.xml.microdom.MicroElement;
import com.helger.xml.microdom.serialize.MicroWriter;
import com.helger.xml.serialize.write.EXMLSerializeXMLDeclaration;
import com.helger.xml.serialize.write.XMLWriterSettings;

/**
 * Create an HTML report of a validation result list. The settings are shared with the PDF report
 * ({@link AbstractPhiveReportSettings}) and the report is rendered from the shared view model
 * {@link PhiveReportModel}. To change the output, override the <code>create...</code> methods,
 * which are the same as in the PDF report.
 *
 * @author Philip Helger
 * @since 12.0.0
 */
@NotThreadSafe
public class PhiveHtmlHelper extends AbstractPhiveReportSettings <PhiveHtmlHelper>
{
  /** The URL linked in the footer */
  public static final String PHIVE_URL = "https://github.com/phax/phive";

  private final ICommonsList <String> m_aCssInlines = new CommonsArrayList <> ();
  private final ICommonsList <String> m_aCssLinks = new CommonsArrayList <> ();

  /**
   * Constructor
   *
   * @param aDisplayLocale
   *        The locale of the report. May not be <code>null</code>.
   */
  public PhiveHtmlHelper (@NonNull final Locale aDisplayLocale)
  {
    super (aDisplayLocale);
  }

  /**
   * Add the default stylesheet {@link CPhiveHtmlCss#DEFAULT_STYLESHEET} as the first inline CSS.
   *
   * @return this for chaining
   */
  @NonNull
  public PhiveHtmlHelper useDefaultCSS ()
  {
    m_aCssInlines.add (0, CPhiveHtmlCss.DEFAULT_STYLESHEET);
    return this;
  }

  /**
   * @param sCss
   *        Inline CSS to add to the HTML document. May not be <code>null</code>.
   * @return this for chaining
   */
  @NonNull
  public PhiveHtmlHelper addCssInline (@NonNull final String sCss)
  {
    ValueEnforcer.notNull (sCss, "Css");
    m_aCssInlines.add (sCss);
    return this;
  }

  /**
   * @param sHref
   *        The URL of a stylesheet to link in the HTML document. May not be <code>null</code>.
   * @return this for chaining
   */
  @NonNull
  public PhiveHtmlHelper addCssLink (@NonNull final String sHref)
  {
    ValueEnforcer.notNull (sHref, "Href");
    m_aCssLinks.add (sHref);
    return this;
  }

  @NonNull
  private static IMicroElement _createElement (@NonNull final String sTagName, @NonNull final String... aCssClasses)
  {
    final IMicroElement ret = new MicroElement (sTagName);
    final String sClasses = StringImplode.imploder ().separator (' ').source (aCssClasses).filterNonEmpty ().build ();
    if (StringHelper.isNotEmpty (sClasses))
      ret.setAttribute ("class", sClasses);
    return ret;
  }

  /**
   * Create a <code>div</code> element with the provided CSS classes.
   *
   * @param aCssClasses
   *        The CSS classes. Empty ones are ignored.
   * @return The new element. Never <code>null</code>.
   */
  @NonNull
  protected static IMicroElement createDiv (@NonNull final String... aCssClasses)
  {
    return _createElement ("div", aCssClasses);
  }

  /**
   * Create a <code>span</code> element with the provided text and CSS classes.
   *
   * @param sText
   *        The text. May not be <code>null</code>.
   * @param aCssClasses
   *        The CSS classes. Empty ones are ignored.
   * @return The new element. Never <code>null</code>.
   */
  @NonNull
  protected static IMicroElement createSpan (@NonNull final String sText, @NonNull final String... aCssClasses)
  {
    final IMicroElement ret = _createElement ("span", aCssClasses);
    ret.addText (sText);
    return ret;
  }

  /**
   * Create a row of a label and a value.
   *
   * @param sLabel
   *        The label. May not be <code>null</code>.
   * @param aValue
   *        The value node. May not be <code>null</code>.
   * @return The new element. Never <code>null</code>.
   */
  @NonNull
  protected static IMicroElement createLabelValue (@NonNull final String sLabel, @NonNull final IMicroNode aValue)
  {
    final IMicroElement ret = new MicroElement ("div");
    ret.addChild (createSpan (sLabel + ": ", CPhiveHtmlCss.CSS_LABEL));
    ret.addChild (aValue);
    return ret;
  }

  /**
   * Create a row of a label and a textual value.
   *
   * @param sLabel
   *        The label. May not be <code>null</code>.
   * @param sValue
   *        The value. May not be <code>null</code>.
   * @param aAdditionalValueCssClasses
   *        Additional CSS classes of the value.
   * @return The new element. Never <code>null</code>.
   */
  @NonNull
  protected static IMicroElement createLabelValue (@NonNull final String sLabel,
                                                   @NonNull final String sValue,
                                                   @NonNull final String... aAdditionalValueCssClasses)
  {
    return createLabelValue (sLabel,
                             createSpan (sValue,
                                         ArrayHelper.getConcatenated (CPhiveHtmlCss.CSS_VALUE,
                                                                      aAdditionalValueCssClasses)));
  }

  @NonNull
  private static IMicroElement _createHeading (@NonNull final String sTagName, @NonNull final String sText)
  {
    final IMicroElement ret = new MicroElement (sTagName);
    ret.addText (sText);
    return ret;
  }

  /**
   * Create the title of the report with the validation date and time and the optional vendor.
   *
   * @param aModel
   *        The report model. May not be <code>null</code>.
   * @return The created nodes. Never <code>null</code>.
   */
  @NonNull
  protected IMicroNode createTitle (@NonNull final PhiveReportModel aModel)
  {
    final MicroContainer ret = new MicroContainer ();
    ret.addChild (_createHeading ("h1", getLabel (EPhiveResultLabel.VALIDATION_RESULT)));

    final IMicroElement eCreatedAt = createLabelValue (getLabel (EPhiveResultLabel.VALIDATED_AT),
                                                       aModel.validatedAtText ());
    eCreatedAt.setAttribute ("class", CPhiveHtmlCss.CSS_VALIDATED_AT);
    ret.addChild (eCreatedAt);

    if (aModel.vendorName () != null)
    {
      final IMicroNode aValue;
      if (aModel.vendorURL () != null)
      {
        final IMicroElement eValue = _createElement ("span", CPhiveHtmlCss.CSS_VALUE);
        final IMicroElement eLink = eValue.addElement ("a");
        eLink.setAttribute ("href", aModel.vendorURL ());
        eLink.addText (aModel.vendorName ());
        aValue = eValue;
      }
      else
        aValue = createSpan (aModel.vendorName (), CPhiveHtmlCss.CSS_VALUE);
      final IMicroElement eValidatedBy = createLabelValue (getLabel (EPhiveResultLabel.VALIDATED_BY), aValue);
      eValidatedBy.setAttribute ("class", CPhiveHtmlCss.CSS_VALIDATED_BY);
      ret.addChild (eValidatedBy);
    }
    return ret;
  }

  /**
   * Create the section with information about the VES.
   *
   * @param aVES
   *        The VES. May not be <code>null</code>.
   * @return The created element. Never <code>null</code>.
   */
  @NonNull
  protected IMicroElement createVESSection (@NonNull final IValidationExecutorSet <?> aVES)
  {
    final boolean bDeprecated = aVES.getStatus ().isDeprecated ();
    final IMicroElement ret = createDiv (CPhiveHtmlCss.CSS_VES, bDeprecated ? CPhiveHtmlCss.CSS_VES_DEPRECATED : "");
    ret.addChild (_createHeading ("h2", getLabel (EPhiveResultLabel.VALIDATION_EXECUTOR_SET)));
    ret.addChild (createLabelValue (getLabel (EPhiveResultLabel.VESID), aVES.getID ().getAsSingleID ()));
    ret.addChild (createLabelValue (getLabel (EPhiveResultLabel.NAME), aVES.getDisplayName ()));
    if (bDeprecated)
      ret.addChild (createLabelValue (getLabel (EPhiveResultLabel.DEPRECATED), getLabel (EPhiveResultLabel.TRUE)));
    return ret;
  }

  /**
   * Create the section with the metadata of the source document.
   *
   * @param aSourceDocument
   *        The source document. May not be <code>null</code>.
   * @param sSizeText
   *        The formatted size including the unit. May not be <code>null</code>.
   * @return The created element. Never <code>null</code>.
   */
  @NonNull
  protected IMicroElement createSourceDocumentSection (@NonNull final ValidationSourceDocument aSourceDocument,
                                                       @NonNull final String sSizeText)
  {
    final IMicroElement ret = createDiv (CPhiveHtmlCss.CSS_SOURCE_DOCUMENT);
    ret.addChild (_createHeading ("h2", getLabel (EPhiveResultLabel.SOURCE_DOCUMENT)));
    if (aSourceDocument.hasFileName ())
      ret.addChild (createLabelValue (getLabel (EPhiveResultLabel.FILE_NAME),
                                      aSourceDocument.getFileName (),
                                      CPhiveHtmlCss.CSS_SOURCE_DOCUMENT_FILE_NAME));
    if (aSourceDocument.hasDescription ())
      ret.addChild (createLabelValue (getLabel (EPhiveResultLabel.DESCRIPTION), aSourceDocument.getDescription ()));
    ret.addChild (createLabelValue (getLabel (EPhiveResultLabel.SIZE), sSizeText));
    ret.addChild (createLabelValue (getLabel (EPhiveResultLabel.SHA256),
                                    aSourceDocument.getSha256Hex (),
                                    CPhiveHtmlCss.CSS_SOURCE_DOCUMENT_HASH));
    return ret;
  }

  /**
   * Create the summary section with the overall result.
   *
   * @param aSummary
   *        The summary. May not be <code>null</code>.
   * @return The created element. Never <code>null</code>.
   */
  @NonNull
  protected IMicroElement createSummarySection (@NonNull final PhiveReportSummary aSummary)
  {
    final String sCssClass = switch (aSummary.validity ())
    {
      case VALID -> CPhiveHtmlCss.CSS_SUMMARY_SUCCESS;
      case INVALID -> CPhiveHtmlCss.CSS_SUMMARY_FAILURE;
      case SKIPPED, NOT_APPLICABLE, UNCLEAR -> CPhiveHtmlCss.CSS_SUMMARY_UNCLEAR;
    };
    final IMicroElement ret = createDiv (CPhiveHtmlCss.CSS_SUMMARY, sCssClass);
    ret.addChild (_createHeading ("h2", getLabel (EPhiveResultLabel.OVERALL_RESULT)));
    ret.addChild (createLabelValue (getLabel (EPhiveResultLabel.OVERALL_RESULT), aSummary.validityText ()));
    if (aSummary.interrupted ())
      ret.addChild (createLabelValue (getLabel (EPhiveResultLabel.INTERRUPTED), getLabel (EPhiveResultLabel.TRUE)));
    ret.addChild (createLabelValue (getLabel (EPhiveResultLabel.HIGHEST_SEVERITY), aSummary.highestSeverityText ()));
    ret.addChild (createLabelValue (getLabel (EPhiveResultLabel.WARNINGS),
                                    Integer.toString (aSummary.warningCount ())));
    ret.addChild (createLabelValue (getLabel (EPhiveResultLabel.ERRORS), Integer.toString (aSummary.errorCount ())));
    if (aSummary.durationText () != null)
      ret.addChild (createLabelValue (getLabel (EPhiveResultLabel.DURATION), aSummary.durationText ()));
    return ret;
  }

  @NonNull
  private static IMicroElement _createCell (@NonNull final String sTagName,
                                            @Nullable final String sCssClass,
                                            @Nullable final String sText)
  {
    final IMicroElement ret = sCssClass == null ? new MicroElement (sTagName) : _createElement (sTagName, sCssClass);
    if (sText != null)
      ret.addText (sText);
    return ret;
  }

  /**
   * Create the table with all errors of a single validation layer. Only called if the layer was
   * executed and has at least one error.
   *
   * @param aLayer
   *        The layer. May not be <code>null</code>.
   * @return The created element. Never <code>null</code>.
   */
  @NonNull
  protected IMicroElement createErrorTable (@NonNull final PhiveReportLayer aLayer)
  {
    final IMicroElement ret = _createElement ("table", CPhiveHtmlCss.CSS_ITEMS);

    final IMicroElement eHeaderRow = ret.addElement ("thead").addElement ("tr");
    eHeaderRow.addChild (_createCell ("th", null, getLabel (EPhiveResultLabel.SEVERITY)));
    eHeaderRow.addChild (_createCell ("th", null, getLabel (EPhiveResultLabel.ERROR_ID)));
    eHeaderRow.addChild (_createCell ("th", null, getLabel (EPhiveResultLabel.FIELD)));
    if (aLayer.showLocationColumn ())
      eHeaderRow.addChild (_createCell ("th", null, getLabel (EPhiveResultLabel.LOCATION)));
    eHeaderRow.addChild (_createCell ("th", null, getLabel (EPhiveResultLabel.ERROR_TEXT)));
    if (aLayer.showTestColumn ())
      eHeaderRow.addChild (_createCell ("th", null, getLabel (EPhiveResultLabel.TEST)));

    final IMicroElement eTbody = ret.addElement ("tbody");
    for (final PhiveReportRow aRow : aLayer.rows ())
    {
      final String sItemCssClass = switch (aRow.severity ())
      {
        case ERROR -> CPhiveHtmlCss.CSS_ITEM_ERROR;
        case WARNING -> CPhiveHtmlCss.CSS_ITEM_WARNING;
        case SUCCESS -> CPhiveHtmlCss.CSS_ITEM_SUCCESS;
      };
      final IMicroElement eRow = _createElement ("tr", CPhiveHtmlCss.CSS_ITEM, sItemCssClass);
      eRow.addChild (_createCell ("td", CPhiveHtmlCss.CSS_ERROR_LEVEL, aRow.severityText ()));
      eRow.addChild (_createCell ("td", CPhiveHtmlCss.CSS_ERROR_ID, aRow.errorID ()));
      eRow.addChild (_createCell ("td", CPhiveHtmlCss.CSS_ERROR_FIELD, aRow.fieldName ()));
      if (aLayer.showLocationColumn ())
        eRow.addChild (_createCell ("td", CPhiveHtmlCss.CSS_ERROR_LOCATION, aRow.locationText ()));
      eRow.addChild (_createCell ("td", CPhiveHtmlCss.CSS_ERROR_TEXT, aRow.errorText ()));
      if (aLayer.showTestColumn ())
        eRow.addChild (_createCell ("td", CPhiveHtmlCss.CSS_ERROR_TEST, aRow.test ()));
      eTbody.addChild (eRow);
    }
    return ret;
  }

  /**
   * Create the section of a single validation layer.
   *
   * @param aLayer
   *        The layer. May not be <code>null</code>.
   * @return The created element. Never <code>null</code>.
   */
  @NonNull
  protected IMicroElement createLayerSection (@NonNull final PhiveReportLayer aLayer)
  {
    final String sCssClass = switch (aLayer.validity ())
    {
      case SKIPPED -> CPhiveHtmlCss.CSS_RESULT_SKIPPED;
      case NOT_APPLICABLE -> CPhiveHtmlCss.CSS_RESULT_NOT_APPLICABLE;
      case VALID -> CPhiveHtmlCss.CSS_RESULT_SUCCESS;
      case INVALID -> CPhiveHtmlCss.CSS_RESULT_FAILURE;
      case UNCLEAR -> CPhiveHtmlCss.CSS_RESULT_UNCLEAR;
    };
    final IMicroElement ret = createDiv (CPhiveHtmlCss.CSS_RESULT, sCssClass);
    ret.addChild (_createHeading ("h3", getLabel (EPhiveResultLabel.VALIDATION_LAYER) + " #" + aLayer.index ()));
    ret.addChild (createLabelValue (getLabel (EPhiveResultLabel.ARTIFACT_TYPE), aLayer.artifactTypeName ()));
    ret.addChild (createLabelValue (getLabel (EPhiveResultLabel.ARTIFACT_PATH),
                                    aLayer.artifactPath (),
                                    CPhiveHtmlCss.CSS_ARTIFACT_PATH));
    ret.addChild (createLabelValue (getLabel (EPhiveResultLabel.LAYER_RESULT), aLayer.validityText ()));

    final IMicroElement eDuration = createLabelValue (getLabel (EPhiveResultLabel.DURATION), aLayer.durationText ());
    eDuration.setAttribute ("class", CPhiveHtmlCss.CSS_DURATION);
    ret.addChild (eDuration);

    if (aLayer.isExecuted () && !aLayer.rows ().isEmpty ())
      ret.addChild (createErrorTable (aLayer));
    return ret;
  }

  /**
   * Create the section with the source data and line numbers.
   *
   * @param sSourceData
   *        The source data. May neither be <code>null</code> nor empty.
   * @return The created element. Never <code>null</code>.
   */
  @NonNull
  protected IMicroElement createSourceDataSection (@NonNull final String sSourceData)
  {
    final IMicroElement ret = createDiv (CPhiveHtmlCss.CSS_SOURCE);
    ret.addChild (_createHeading ("h2", getLabel (EPhiveResultLabel.SOURCE_DATA)));

    final IMicroElement eTable = _createElement ("table", CPhiveHtmlCss.CSS_SOURCE_TABLE);
    final IMicroElement eTbody = eTable.addElement ("tbody");
    final String [] aLines = StringHelper.getExplodedArray ('\n', sSourceData);
    for (int i = 0; i < aLines.length; i++)
    {
      final int nLineNumber = i + 1;
      final String sAnchorID = "L" + nLineNumber;
      final IMicroElement eRow = eTbody.addElement ("tr");
      eRow.setAttribute ("id", sAnchorID);

      // Line number cell with self-referencing anchor
      final IMicroElement eTdNum = eRow.addChild (_createElement ("td", CPhiveHtmlCss.CSS_SOURCE_LINE_NUMBER));
      final IMicroElement eAnchor = eTdNum.addElement ("a");
      eAnchor.setAttribute ("href", "#" + sAnchorID);
      eAnchor.addText (Integer.toString (nLineNumber));

      // Line content cell
      eRow.addChild (_createCell ("td", CPhiveHtmlCss.CSS_SOURCE_LINE_CONTENT, aLines[i]));
    }
    ret.addChild (eTable);
    return ret;
  }

  /**
   * Create the footer with the link to phive.
   *
   * @return The created element. Never <code>null</code>.
   */
  @NonNull
  protected IMicroElement createFooter ()
  {
    final IMicroElement ret = createDiv (CPhiveHtmlCss.CSS_FOOTER);
    ret.addText (getLabel (EPhiveResultLabel.FOOTER_PREFIX));
    final IMicroElement eLink = ret.addElement ("a");
    eLink.setAttribute ("href", PHIVE_URL);
    eLink.addText ("phive");
    ret.addText (getLabel (EPhiveResultLabel.FOOTER_SUFFIX));
    return ret;
  }

  /**
   * Add the report as a <code>div</code> to the provided element.
   *
   * @param aTarget
   *        The element to add to, e.g. the HTML body. May not be <code>null</code>.
   * @param aValidationResultList
   *        The validation results. May not be <code>null</code>.
   */
  public void applyTo (@NonNull final IMicroElement aTarget, @NonNull final ValidationResultList aValidationResultList)
  {
    ValueEnforcer.notNull (aTarget, "Target");
    ValueEnforcer.notNull (aValidationResultList, "ValidationResultList");

    final PhiveReportModel aModel = createReportModel (aValidationResultList);

    final IMicroElement eContainer = createDiv (CPhiveHtmlCss.CSS_RESULTS);
    eContainer.addChild (createTitle (aModel));
    if (aModel.ves () != null)
      eContainer.addChild (createVESSection (aModel.ves ()));
    if (aModel.sourceDocument () != null)
      eContainer.addChild (createSourceDocumentSection (aModel.sourceDocument (), aModel.sourceDocumentSizeText ()));
    eContainer.addChild (createSummarySection (aModel.summary ()));
    for (final PhiveReportLayer aLayer : aModel.layers ())
      eContainer.addChild (createLayerSection (aLayer));
    if (aModel.sourceData () != null)
      eContainer.addChild (createSourceDataSection (aModel.sourceData ()));
    if (aModel.showFooter ())
      eContainer.addChild (createFooter ());
    aTarget.addChild (eContainer);
  }

  /**
   * Create a complete HTML document with the report.
   *
   * @param aValidationResultList
   *        The validation results. May not be <code>null</code>.
   * @return The HTML document. Never <code>null</code>.
   */
  @NonNull
  public IMicroDocument createHtmlDocument (@NonNull final ValidationResultList aValidationResultList)
  {
    ValueEnforcer.notNull (aValidationResultList, "ValidationResultList");

    final IMicroDocument aDoc = new MicroDocument ();
    aDoc.addChild (new MicroDocumentType ("html", null, null));
    final IMicroElement eHtml = aDoc.addElement ("html");
    eHtml.setAttribute ("lang", getDisplayLocale ().getLanguage ());

    // Head
    final IMicroElement eHead = eHtml.addElement ("head");
    eHead.addElement ("meta").setAttribute ("charset", StandardCharsets.UTF_8.name ());
    {
      final IMicroElement eMeta = eHead.addElement ("meta");
      eMeta.setAttribute ("name", "generator");
      eMeta.setAttribute ("content", "phive v" + CPhiveVersion.BUILD_VERSION);
    }
    eHead.addElement ("title").addText (getLabel (EPhiveResultLabel.VALIDATION_RESULT));

    // CSS links
    for (final String sHref : m_aCssLinks)
    {
      final IMicroElement eLink = eHead.addElement ("link");
      eLink.setAttribute ("rel", "stylesheet");
      eLink.setAttribute ("href", sHref);
    }

    // Inline CSS
    for (final String sCss : m_aCssInlines)
      eHead.addElement ("style").addText (sCss);

    // Body
    applyTo (eHtml.addElement ("body"), aValidationResultList);
    return aDoc;
  }

  /**
   * Create a complete HTML document with the report as a String.
   *
   * @param aValidationResultList
   *        The validation results. May not be <code>null</code>.
   * @return The HTML. Never <code>null</code>.
   */
  @NonNull
  public String createHtml (@NonNull final ValidationResultList aValidationResultList)
  {
    return createHtml (aValidationResultList, new XMLWriterSettings ());
  }

  /**
   * Create a complete HTML document with the report as a String.
   *
   * @param aValidationResultList
   *        The validation results. May not be <code>null</code>.
   * @param aXWS
   *        The XML writer settings to use. May not be <code>null</code>.
   * @return The HTML. Never <code>null</code>.
   */
  @NonNull
  public String createHtml (@NonNull final ValidationResultList aValidationResultList,
                            @NonNull final XMLWriterSettings aXWS)
  {
    final IMicroDocument aHtml = createHtmlDocument (aValidationResultList);
    return MicroWriter.getNodeAsString (aHtml,
                                        aXWS.getClone ()
                                            .setSerializeXMLDeclaration (EXMLSerializeXMLDeclaration.IGNORE));
  }
}
