package com.lasopro.ministore.fel;

/** Error de una operación FEL, con lo que se sabe de su resultado. */
public class FelException extends RuntimeException {

    public enum Resultado {
        /** Es seguro que la operación no se realizó. */
        NO_REALIZADA,
        /** Se envió pero no se sabe si se realizó: hay que consultar antes de repetirla. */
        INDETERMINADO
    }

    private final Resultado resultado;

    public FelException(Resultado resultado, String mensaje, Throwable causa) {
        super(mensaje, causa);
        this.resultado = resultado;
    }

    public FelException(String mensaje) {
        this(Resultado.NO_REALIZADA, mensaje, null);
    }

    public boolean esIndeterminado() {
        return resultado == Resultado.INDETERMINADO;
    }
}
