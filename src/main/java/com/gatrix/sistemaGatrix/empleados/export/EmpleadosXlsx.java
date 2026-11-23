package com.gatrix.sistemaGatrix.empleados.export;

import com.gatrix.sistemaGatrix.model.service.EmpleadoGestionService.EmpleadoVista;
import com.gatrix.sistemaGatrix.util.export.EstilosXlsx;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.apache.poi.ss.util.CellRangeAddress;
import java.nio.file.*;
import java.io.IOException;
import java.util.List;

public final class EmpleadosXlsx {
    public void escribir(Path destino,List<EmpleadoVista> empleados) throws IOException {
        try(var w=new XSSFWorkbook()) {
            var s=w.createSheet("Empleados");
            EstilosXlsx.cabecera(s,0,EstilosXlsx.encabezado(w),"Código","DNI","Nombres","Apellidos","Cargo","Estado","Usuario","Estado cuenta");
            int fila=1;
            for(var e:empleados) {
                String cargo=switch(e.cargo()) {case ADMINISTRADOR->"Administración";case RECEPCIONISTA->"Recepción";case OPERARIO->"Operaciones";};
                var valores=new String[]{e.codigo(),e.dni(),e.nombres(),e.apellidos(),cargo,e.activo()?"Activo":"Inactivo",e.nombreUsuario(),
                        !e.tieneCuenta()?"Sin cuenta":e.usuarioActivo()?"Habilitada":"Deshabilitada"};
                var r=s.createRow(fila++); for(int i=0;i<valores.length;i++)EstilosXlsx.texto(r,i,valores[i]);
            }
            s.createFreezePane(0,1);s.setAutoFilter(new CellRangeAddress(0,Math.max(0,fila-1),0,7));
            int[] anchos={16,15,32,32,22,16,32,22};for(int i=0;i<anchos.length;i++)s.setColumnWidth(i,anchos[i]*256);
            try(var out=Files.newOutputStream(destino)){w.write(out);}
        }
    }
}
