import { useCallback, useState } from "react";
import { tenantsService, type ImportSource } from "../../service/tenants";
import { errorText } from "../../utils/format";

/** bancos do Saturno disponíveis num servidor SQL Server */
export function useOrigins() {
  const [orig, setOrig] = useState<{
    loading: boolean;
    error?: string;
    sources: ImportSource[];
  }>({ loading: false, sources: [] });
  const search = useCallback(async (server: string) => {
    setOrig({ loading: true, sources: [] });
    try {
      const r = await tenantsService.importSources(server);
      setOrig({ loading: false, sources: r ?? [] });
    } catch (e) {
      setOrig({ loading: false, error: errorText(e), sources: [] });
    }
  }, []);
  return { orig, search };
}
