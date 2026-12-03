// RNF0043/RNF0045: identidade visual estável, independente dos filtros.
const CORES = Object.freeze({
  FACE: "#9f365c", MAQUIAGEM: "#167c80", LABIOS: "#8764aa", OLHOS: "#bc6c25",
  SKINCARE: "#4064ad", HIDRATANTES: "#60904a", BRUMA: "#b94778", LIMPEZA_FACIAL: "#555a77",
});
export const corCategoria = codigo => CORES[codigo] || "#333333";

// RF0056/RN0072: datas exatas inclusivas, agrupadas em até 24 meses civis.
export function periodoInvalido(inicio, fim) {
  const valida = valor => {
    if (!/^\d{4}-\d{2}-\d{2}$/.test(valor) || Number(valor.slice(0, 4)) < 1) return false;
    const data = new Date(`${valor}T00:00:00Z`);
    return Number.isFinite(data.getTime()) && data.toISOString().slice(0, 10) === valor;
  };
  if (![inicio, fim].every(valida)) return "Informe a data inicial e a data final válidas.";
  const [ai, mi] = inicio.split("-").map(Number);
  const [af, mf] = fim.split("-").map(Number);
  const meses = (af - ai) * 12 + mf - mi + 1;
  return fim < inicio || meses > 24 ? "Selecione datas em ordem cronológica, abrangendo de 1 a 24 meses." : null;
}

export function limitesPeriodo(inicio, fim) {
  const erro = periodoInvalido(inicio, fim);
  if (erro) throw new Error(erro);
  return { inicio, fim };
}

function textoCsv(valor) {
  let texto = String(valor ?? "");
  if (/^[\s\uFEFF]*[=+@-]/.test(texto) || /^[\t\r\n]/.test(texto)) texto = "'" + texto;
  return `"${texto.replaceAll('"', '""')}"`;
}

// RF0058: exporta o mesmo snapshot exibido, incluindo meses sem vendas.
export function gerarCsv(resultado) {
  const linhas = [["Início", "Fim", "Mês/ano", "Código da categoria", "Categoria", "Valor de venda"].map(textoCsv).join(";")];
  resultado.meses.forEach((mes, i) => {
    const [ano, numero] = mes.split("-");
    resultado.series.forEach(serie => linhas.push([
      resultado.inicio, resultado.fim, `${numero}/${ano}`, serie.categoria, serie.descricao,
    ].map(textoCsv).concat(Number(serie.valores[i]).toFixed(2).replace(".", ",")).join(";")));
  });
  return "\uFEFF" + linhas.join("\r\n") + "\r\n";
}
