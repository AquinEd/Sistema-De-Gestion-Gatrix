package com.gatrix.sistemaGatrix.controller;

import javafx.scene.control.TextField;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

/** Casos compartidos aplicados a cada control real, no solo al formatter aislado. */
final class MascarasNumericas81 {
    static void entero(TextField f) {
        f.clear();
        for(char c:"1234".toCharArray())f.replaceSelection(Character.toString(c));
        assertEquals("1234",f.getText());assertEquals(4,f.getCaretPosition());
        f.selectRange(1,3);f.replaceSelection("98");assertEquals("1984",f.getText());assertEquals(3,f.getCaretPosition());
        f.positionCaret(2);f.replaceSelection("7");assertEquals("19784",f.getText());assertEquals(3,f.getCaretPosition());
        f.deletePreviousChar();assertEquals("1984",f.getText());assertEquals(2,f.getCaretPosition());
        f.deleteNextChar();assertEquals("194",f.getText());assertEquals(2,f.getCaretPosition());
        f.clear();f.replaceSelection("2147483647");assertEquals("2147483647",f.getText());
        f.positionCaret(5);f.replaceSelection("9");assertEquals("2147483647",f.getText());assertEquals(5,f.getCaretPosition());
        f.selectRange(0,10);
        for(var invalido:List.of("-5","+5","1,5","1.5"," 5 ","a12b","99999999999")) {
            f.replaceSelection(invalido);assertEquals("2147483647",f.getText(),invalido);assertEquals(10,f.getCaretPosition());
        }
        f.deleteNextChar();assertEquals("",f.getText());assertEquals(0,f.getCaretPosition());
        f.replaceSelection("0");assertEquals("0",f.getText());
    }
    static void decimal(TextField f) {
        f.clear();f.replaceSelection("12,50");assertEquals("12,50",f.getText());
        f.selectRange(0,2);f.replaceSelection("9");assertEquals("9,50",f.getText());assertEquals(1,f.getCaretPosition());
        f.positionCaret(3);f.deletePreviousChar();assertEquals("9,0",f.getText());
        f.clear();f.replaceSelection("9999999999.99");assertEquals("9999999999.99",f.getText());
        f.selectAll();
        for(var invalido:List.of("-5","+5","1.234","1,234","1,2.3"," 5 ","a12b","10000000000.00")) {
            f.replaceSelection(invalido);assertEquals("9999999999.99",f.getText(),invalido);
        }
        f.clear();f.replaceSelection(".5");assertEquals(".5",f.getText());
        f.clear();f.replaceSelection(",5");assertEquals(",5",f.getText());
        f.clear();f.replaceSelection("1.");assertEquals("1.",f.getText());
        f.clear();f.replaceSelection(".");assertEquals(".",f.getText(),"Borrador permitido, no un importe guardable");
        f.clear();assertEquals("",f.getText());
    }
}
