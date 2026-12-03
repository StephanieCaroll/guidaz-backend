package guidaz_api.util;

import guidaz_api.exception.DadoInvalidoException;
import guidaz_api.model.usuario.Usuario;

import java.time.LocalDate;
import java.time.Period;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.regex.Pattern;

public final class ValidadorCadastro {

    private static final Pattern EMAIL = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    private static final DateTimeFormatter DATA_BR =
            DateTimeFormatter.ofPattern("dd/MM/uuuu").withResolverStyle(ResolverStyle.STRICT);

    private ValidadorCadastro() {}

    public static void validar(Usuario u) {
        if (u == null) throw new DadoInvalidoException("Dados de cadastro não informados.");
        if (vazio(u.getNome()) || u.getNome().trim().length() < 3) {
            throw new DadoInvalidoException("Informe o nome completo.");
        }
        if (vazio(u.getEmail()) || !EMAIL.matcher(u.getEmail().trim()).matches()) {
            throw new DadoInvalidoException("Informe um e-mail válido.");
        }
        if (vazio(u.getSenha()) || u.getSenha().length() < 6) {
            throw new DadoInvalidoException("A senha deve ter ao menos 6 caracteres.");
        }
        if (vazio(u.getTelefone())) {
            throw new DadoInvalidoException("Informe o telefone.");
        }
        if (!cpfValido(u.getCpf())) {
            throw new DadoInvalidoException("CPF inválido.");
        }
        LocalDate nascimento = parseNascimento(u.getNascimento());
        if (nascimento == null) {
            throw new DadoInvalidoException("Data de nascimento inválida.");
        }
        int idade = Period.between(nascimento, LocalDate.now()).getYears();
        if (idade < 18) throw new DadoInvalidoException("É necessário ter 18 anos ou mais.");
        if (idade > 110) throw new DadoInvalidoException("Data de nascimento inválida.");
    }

    public static boolean cpfValido(String cpf) {
        if (cpf == null) return false;
        String d = cpf.replaceAll("\\D", "");
        if (d.length() != 11 || d.chars().distinct().count() == 1) return false;
        for (int t = 9; t < 11; t++) {
            int soma = 0;
            for (int i = 0; i < t; i++) soma += (d.charAt(i) - '0') * (t + 1 - i);
            int dv = (soma * 10) % 11;
            if (dv == 10) dv = 0;
            if (dv != d.charAt(t) - '0') return false;
        }
        return true;
    }

    public static LocalDate parseNascimento(String texto) {
        if (texto == null) return null;
        try {
            return LocalDate.parse(texto.trim(), DATA_BR);
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    public static boolean vazio(String s) {
        return s == null || s.isBlank();
    }
}
