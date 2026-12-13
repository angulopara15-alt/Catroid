/*
 * Catroid: An on-device visual programming system for Android devices
 * Copyright (C) 2010-2025  The Catrobat Team
 * (<http://developer.catrobat.org/credits>)
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Affero General Public License as
 * published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version.
 *
 * An additional term exception under section 7 of the GNU Affero
 * General Public License, version 3, is available at
 * http://developer.catrobat.org/license_additional_term
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU Affero General Public License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */
package org.catrobat.catroid.io;

import android.util.Log;

import org.catrobat.catroid.formulaeditor.Functions;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.OutputKeys;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;

/**
 * Hace que se puedan abrir proyectos creados con otras versiones de Catroid (por ejemplo
 * "NewCatroid"), cuyos bloques o funciones este Catroid no conoce.
 *
 * - Un bloque desconocido se cambia por una nota (o por un "Fijar variable" comentado, si el
 *   bloque guardaba una variable) y queda DESACTIVADO, para no romper el resto del proyecto.
 * - "Fijar volumen del sonido" se cambia por "Fijar volumen".
 * - Una función desconocida (por ejemplo VIDEO_PLAYING) se cambia por el número 0.
 *
 * Antes de modificar el archivo se guarda una copia: code.xml.original
 */
public final class ProjectCompatibilitySanitizer {

	private static final String TAG = ProjectCompatibilitySanitizer.class.getSimpleName();
	private static final String BRICKS_PACKAGE = "org.catrobat.catroid.content.bricks.";
	private static final String BACKUP_SUFFIX = ".original";

	private ProjectCompatibilitySanitizer() {
	}

	/**
	 * @return true si se cambió algo en el archivo.
	 */
	public static boolean sanitize(File codeXml) {
		try {
			DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
			Document document = factory.newDocumentBuilder().parse(codeXml);

			int changes = replaceUnknownBricks(document) + replaceUnknownFunctions(document);
			if (changes == 0) {
				return false;
			}

			backup(codeXml);
			write(document, codeXml);
			Log.i(TAG, "Proyecto adaptado: " + changes + " elementos no compatibles reemplazados.");
			return true;
		} catch (Exception e) {
			Log.e(TAG, "No se pudo adaptar el proyecto: " + Log.getStackTraceString(e));
			return false;
		}
	}

	private static int replaceUnknownBricks(Document document) {
		List<Element> bricks = new ArrayList<>();
		NodeList nodes = document.getElementsByTagName("brick");
		for (int i = 0; i < nodes.getLength(); i++) {
			bricks.add((Element) nodes.item(i));
		}

		int replaced = 0;
		for (Element brick : bricks) {
			String type = brick.getAttribute("type");
			if (type.isEmpty() || brickClassExists(type) || containsBricks(brick)) {
				continue;
			}

			if ("SetSoundVolumeBrick".equals(type)) {
				brick.setAttribute("type", "SetVolumeToBrick");
				removeChildren(brick, "sound");
			} else if (getChild(brick, "userVariable") != null) {
				replaceByCommentedSetVariable(document, brick);
			} else {
				replaceByNote(document, brick, type);
			}
			replaced++;
		}
		return replaced;
	}

	private static boolean brickClassExists(String type) {
		try {
			Class.forName(BRICKS_PACKAGE + type);
			return true;
		} catch (ClassNotFoundException e) {
			return false;
		}
	}

	// Solo se reemplazan bloques simples, nunca bloques que contienen otros bloques.
	private static boolean containsBricks(Element brick) {
		NodeList children = brick.getChildNodes();
		for (int i = 0; i < children.getLength(); i++) {
			Node child = children.item(i);
			if (child instanceof Element) {
				String name = child.getNodeName();
				if (name.equals("brickList") || name.endsWith("Bricks")) {
					return true;
				}
			}
		}
		return false;
	}

	// Se conserva userVariable (definición o referencia) para no romper las referencias del XML.
	private static void replaceByCommentedSetVariable(Document document, Element brick) {
		Element userVariable = getChild(brick, "userVariable");
		Element brickId = getChild(brick, "brickId");

		List<Node> toRemove = new ArrayList<>();
		NodeList children = brick.getChildNodes();
		for (int i = 0; i < children.getLength(); i++) {
			Node child = children.item(i);
			if (child != userVariable && child != brickId) {
				toRemove.add(child);
			}
		}
		for (Node node : toRemove) {
			brick.removeChild(node);
		}

		brick.setAttribute("type", "SetVariableBrick");
		brick.insertBefore(textElement(document, "commentedOut", "true"), userVariable);
		brick.insertBefore(formulaList(document, "VARIABLE", "NUMBER", "0"), userVariable);
	}

	private static void replaceByNote(Document document, Element brick, String originalType) {
		Element brickId = getChild(brick, "brickId");

		List<Node> toRemove = new ArrayList<>();
		NodeList children = brick.getChildNodes();
		for (int i = 0; i < children.getLength(); i++) {
			if (children.item(i) != brickId) {
				toRemove.add(children.item(i));
			}
		}
		for (Node node : toRemove) {
			brick.removeChild(node);
		}

		brick.setAttribute("type", "NoteBrick");
		brick.appendChild(textElement(document, "commentedOut", "true"));
		brick.appendChild(formulaList(document, "NOTE", "STRING", "No compatible: " + originalType));
	}

	private static Element formulaList(Document document, String category, String type, String value) {
		Element formula = document.createElement("formula");
		formula.setAttribute("category", category);
		formula.appendChild(document.createElement("additionalChildren"));
		formula.appendChild(textElement(document, "type", type));
		formula.appendChild(textElement(document, "value", value));

		Element list = document.createElement("formulaList");
		list.appendChild(formula);
		return list;
	}

	private static Element textElement(Document document, String name, String text) {
		Element element = document.createElement(name);
		element.setTextContent(text);
		return element;
	}

	private static int replaceUnknownFunctions(Document document) {
		List<Element> types = new ArrayList<>();
		NodeList nodes = document.getElementsByTagName("type");
		for (int i = 0; i < nodes.getLength(); i++) {
			types.add((Element) nodes.item(i));
		}

		int replaced = 0;
		for (Element typeElement : types) {
			if (!"FUNCTION".equals(typeElement.getTextContent().trim())) {
				continue;
			}
			Node parent = typeElement.getParentNode();
			if (!(parent instanceof Element)) {
				continue;
			}
			Element formulaElement = (Element) parent;
			Element valueElement = getChild(formulaElement, "value");
			if (valueElement == null || Functions.getFunctionByValue(valueElement.getTextContent().trim()) != null) {
				continue;
			}

			removeChildren(formulaElement, "leftChild");
			removeChildren(formulaElement, "rightChild");
			typeElement.setTextContent("NUMBER");
			valueElement.setTextContent("0");
			replaced++;
		}
		return replaced;
	}

	private static Element getChild(Element parent, String name) {
		NodeList children = parent.getChildNodes();
		for (int i = 0; i < children.getLength(); i++) {
			Node child = children.item(i);
			if (child instanceof Element && child.getNodeName().equals(name)) {
				return (Element) child;
			}
		}
		return null;
	}

	private static void removeChildren(Element parent, String name) {
		Element child = getChild(parent, name);
		while (child != null) {
			parent.removeChild(child);
			child = getChild(parent, name);
		}
	}

	private static void backup(File codeXml) throws IOException {
		File backup = new File(codeXml.getParentFile(), codeXml.getName() + BACKUP_SUFFIX);
		if (!backup.exists()) {
			Files.copy(codeXml.toPath(), backup.toPath(), StandardCopyOption.REPLACE_EXISTING);
		}
	}

	private static void write(Document document, File target) throws Exception {
		File temp = new File(target.getParentFile(), target.getName() + ".tmp-compat");
		try {
			document.setXmlStandalone(true);
			Transformer transformer = TransformerFactory.newInstance().newTransformer();
			transformer.setOutputProperty(OutputKeys.ENCODING, "UTF-8");
			transformer.setOutputProperty(OutputKeys.INDENT, "no");
			transformer.transform(new DOMSource(document), new StreamResult(temp));
			Files.move(temp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING);
		} finally {
			if (temp.exists()) {
				//noinspection ResultOfMethodCallIgnored
				temp.delete();
			}
		}
	}
}
