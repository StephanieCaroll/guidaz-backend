package guidaz_api.security;

import guidaz_api.exception.AcessoNegadoException;

/** Usuário extraído do token JWT. O id é único apenas dentro do perfil (aluno ou instrutor). */
public record UsuarioAutenticado(Long id, String perfil) {

    public boolean ehAluno() { return "aluno".equalsIgnoreCase(perfil); }

    public boolean ehInstrutor() { return "instrutor".equalsIgnoreCase(perfil); }

    public void exigirAluno(Long alunoId) {
        if (!ehAluno() || id == null || !id.equals(alunoId)) {
            throw new AcessoNegadoException("Você não tem permissão para esta operação.");
        }
    }

    public void exigirInstrutor(Long instrutorId) {
        if (!ehInstrutor() || id == null || !id.equals(instrutorId)) {
            throw new AcessoNegadoException("Você não tem permissão para esta operação.");
        }
    }
}
