/** Problem Details (RFC 9457) como lo devuelve la API; errorCode es el codigo estable para decidir que hacer. */
export interface Problem {
  type?: string;
  title?: string;
  status: number;
  detail?: string;
  errorCode?: string;
  timestamp?: string;
  fieldErrors?: Record<string, string>;
}
