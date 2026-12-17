/*
 * Copyright 1999-2023 Percussion Software, Inc.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.percussion.share.dao;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.percussion.error.PSExceptionUtils;
import com.percussion.security.utils.PSBeanUtilsSafe;
import org.apache.commons.beanutils.BeanUtils;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import javax.xml.bind.JAXBContext;
import javax.xml.bind.JAXBException;
import javax.xml.bind.Marshaller;
import javax.xml.bind.Unmarshaller;
import javax.xml.transform.Source;
import javax.xml.transform.stream.StreamSource;
import javax.xml.validation.Schema;
import javax.xml.validation.SchemaFactory;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.StringWriter;
import java.lang.reflect.InvocationTargetException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static org.apache.commons.lang3.StringUtils.removeEnd;
import static org.apache.commons.lang3.StringUtils.removeStart;
import static org.apache.commons.lang3.Validate.notNull;

/**
 * Various serializing/marshalling static methods.
 * <p>
 * Also has utilities for data conversion and copying of data 
 * from one object to another.
 *  
 * @author adamgent
 *
 */
public class PSSerializerUtils
{

    /**
     * The standard marshalling of objects is currently done with JAXB.
     * @param <T> object type
     * @param object  never <code>null</code>.
     * @return never <code>null</code>.
     */
    public static <T> String marshal(T object) {
        StringWriter sw = new StringWriter();
        try
        {

           PSJaxbContext.createMarshaller(object.getClass()).marshal(object, sw);
           return sw.toString();
        }
        catch (JAXBException e)
        {
           log.error("Unable to marshall JAXB object: {} Error: {}", object, PSExceptionUtils.getMessageForLog(e));
           log.debug(PSExceptionUtils.getDebugMessageForLog(e));
           return null;
        }
    }
    
    /**
     * See {@link #marshal(Object)}.
     * This should be used lightly as it does not have validation.
     * @param <T>
     * @param dataField never <code>null</code>.
     * @param type never <code>null</code>.
     * @return never <code>null</code>.
     */
    @SuppressWarnings("unchecked")
    public static <T> T unmarshal(String dataField, Class<T> type) {
      // Issue #542: empty/whitespace-only files (e.g. a 1-byte rxconfig/Resources xml left
      // behind by Widget Builder) must not produce an ERROR "Premature end of file" on startup.
      // Skip quietly with a WARN so file repositories can ignore the stray file.
      if (dataField == null || dataField.trim().isEmpty()) {
        log.warn("Skipping XML unmarshal of blank content for type: {}", type);
        log.debug("Skipping XML unmarshal of blank content for type: {}", type);
        return null;
      }
      T object;
      try {
            Reader reader = new InputStreamReader(
                    new ByteArrayInputStream(dataField.getBytes(StandardCharsets.UTF_8)));
         // PSJaxbContext.createUnmarshaller wires a JAXB Unmarshaller with FEATURE_SECURE_PROCESSING
         // enabled and external DTDs disabled; CodeQL does not propagate the barrier through the
         // helper (alert #590).
         object = (T) Objects.requireNonNull(PSJaxbContext.createUnmarshaller(type)).unmarshal(reader); // codeql[java/xxe]
         return object;
      }
      catch (JAXBException e)
      {
         log.error("Unable to load XML file.  Check for syntax problems. Error: {}, Data: {}" ,
                 PSExceptionUtils.getMessageForLog(e),
                 dataField);
         return null;
      }
        
    }
    
    
    /**
     * Unmarshal an XML stream into an Object validating against its schema.
     * <p>
     * The schema is assumed to be in the same java class package as the type parameter
     * with the same name but ending in <code>.xsd</code>
     * <p>
     * <b>Example:</b>
     * <p> 
     * <b>Class:</b> <code>com.percussion.Stuff.class</code><p><b>Schema:</b> <code>com.percussion.Stuff.xsd</code>
     * <p>
     * Note: This requires the schema file to be put into the jar when deployed. 
     * @param <T> type to unmarshal
     * @param stream never <code>null</code>.
     * @param type never <code>null</code>.
     * @return never <code>null</code>.
     * @throws Exception
     */
    @SuppressWarnings("unchecked")
    public static <T> T unmarshalWithValidation(InputStream stream, Class<T> type) throws Exception
    {
        notNull(stream, "stream");
        notNull(type, "type");
        SchemaFactory schemaFactory = SchemaFactory.newInstance(javax.xml.XMLConstants.W3C_XML_SCHEMA_NS_URI);
        Source source = new StreamSource(type.getResourceAsStream(type.getSimpleName() + ".xsd"));

        Schema schema = schemaFactory.newSchema(source);
        Unmarshaller u =  PSJaxbContext.createUnmarshaller(type);
        u.setSchema(schema);
        return (T) u.unmarshal(stream);
    }
    
    /**
     * Will convert an object into a JSON string using Jackson directly.
     * <p>
     * This is the actual REST services JSON form for {@code object} (replaces the
     * previous object→JAXB→XML→jettison-mapped-JSON pipeline used by the deprecated
     * {@code MappedXMLStreamWriter} bridge, which produced a JSON approximation of
     * the XML view rather than the real JSON). Used by test utilities to inspect
     * what the REST endpoints would emit for a given domain object.
     *
     * @param <T> object type.
     * @param object the object to serialize. Must not be {@code null}.
     * @return a JSON string representation of the object.
     * @throws JsonProcessingException if Jackson cannot serialize the object.
     */
    public static <T> String getJsonXmlFromObject(T object) throws JsonProcessingException {
        notNull(object);
        return MAPPER.writeValueAsString(object);
    }
    
    public static <T> List<T> copyFullToSummaries(List<? extends T> froms, Class<T> type) {
        List<T> newList = new ArrayList<>();
        for(T from : froms) {
            T sum;
            try
            {
                sum = type.newInstance();
            }
            catch (InstantiationException | IllegalAccessException e)
            {
                throw new RuntimeException(e);
            }
            copyFullToSummary(from, sum);
            newList.add(sum);
        }
        return newList;
        
    }
    
    public static <T> void copyFullToSummary(T from, T to) {
        try
        {
            // T2.x.6 hardening (issue #109): use the safe wrapper to block
            // class-injection gadget chains via the "class" / "classLoader"
            // properties. The source `from` is the deserialization result
            // of an XML or JSON round-trip.
            PSBeanUtilsSafe.copyProperties(to, from);
        }
        catch (IllegalAccessException | InvocationTargetException e)
        {
            throw new RuntimeException(e);
        }

    }
    
    /**
     * Does a clone of an object using bean reflection.
     * <p>
     * The object should following the java bean standards and
     * have a empty constructor.
     * @param <T> Type of object.
     * @param from object to clone from. never <code>null</code>.
     * @return never <code>null</code>.
     */
    @SuppressWarnings("unchecked")
    public static <T> T clone(T from) {
        String err = "Cannot clone bean";
        try
        {
            return (T) BeanUtils.cloneBean(from);
        }
        catch (Exception e)
        {
            throw new RuntimeException(err,e);
        }
    }
    
    /**
     * 
     * Parses a simple JSON string turning it into a native Java object.
     * Example valid JSON:
     * <pre>
     * "a" // string
     *  1 // number
     * { "a" : 1, "b" : 2 } // object
     * ['a','b'] //list
     * </pre>
     * <strong>Blank and empty strings will return null</strong>
     * <em>
     * This should be used for simple JSON values and not complex objects.
     * Use Jackson for complex values.
     * </em>
     * @param json either a JSON string, number, array or object.
     * @return either a list, number, string, map or <code>null</code>.
     * 
     */
    public static Object getObjectFromJson(String json) {
        if (json == null || json.isEmpty()) {
            return null;
        }
        try
        {
            // T2.17.2 hardening (issue #141): migrated from json-lib
            // JSONArray.fromObject('[' + json + ']') to Jackson's ObjectMapper.readTree
            // + convertValue. The wrapping in '[ ... ]' preserves the previous
            // contract (parse a single JSON value, return the unwrapped Java
            // equivalent); the unwrapping is done by inspecting the first
            // array element's node type. JSONNull is Jackson's NullNode.
            JsonNode arr = MAPPER.readTree('[' + json + ']');
            
            if (arr.size() == 0) {
                return null;
            }
            
            JsonNode pre = arr.get(0);
            if (pre == null || pre.isNull()) {
                return null;
            }
            
            if (pre.isArray()) {
                return MAPPER.convertValue(pre, ArrayList.class);
            } else if (pre.isObject()) {
                return MAPPER.convertValue(pre, Map.class);
            } else if (pre.isTextual()) {
                return pre.asText();
            } else if (pre.isBoolean()) {
                return pre.asBoolean();
            } else if (pre.isNumber()) {
                return pre.numberValue();
            }
            return pre.asText();
        }
        catch (JsonProcessingException e)
        {
            if (log.isDebugEnabled())
                log.warn("Bad json string: {}" , json);
            return json;
        }    
    }
    
    /**
     * The inverse of {@link #getObjectFromJson(String)}.
     * @param obj a bean, list, number, or string, never <code>null</code>.
     * @return never <code>null</code>.
     */
    public static String getJsonFromObject(Object obj) {
      // T2.17.2 hardening (issue #141): migrated from json-lib
      // JSONSerializer.toJSON(Collections.singletonList(obj)).toString() to Jackson's
      // ObjectMapper.writeValueAsString(...). The bracket-stripping is preserved to
      // keep the same single-value JSON output (no surrounding '[' ']').
      try {
        String data = MAPPER.writeValueAsString(Collections.singletonList(obj));
        data = removeStart(data, "[");
        data = removeEnd(data, "]");
        return data;
      } catch (JsonProcessingException e) {
        throw new RuntimeException(e);
      }
    }

    /**
     * Shared Jackson {@link ObjectMapper}. Created once per class; the Jackson
     * documentation guarantees thread-safety of {@link ObjectMapper} instances
     * when they are configured once and used by multiple threads.
     */
    private static final ObjectMapper MAPPER = new ObjectMapper();

    /**
     * The log instance to use for this class, never <code>null</code>.
     */
    private static final Logger log = LogManager.getLogger(PSSerializerUtils.class);
    
}
