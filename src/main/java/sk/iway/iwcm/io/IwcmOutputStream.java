package sk.iway.iwcm.io;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.Objects;

import sk.iway.iwcm.DBPool;
import sk.iway.iwcm.PkeyGenerator;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.io.s3.S3OutputStream;
import sk.iway.iwcm.system.cluster.ClusterDB;

/**
 * Writes CMS files to local, database or S3 storage.
 * S3 content is staged locally and published on close; abort a failed source copy to discard its staged data.
 *
 *@Title webjet4
 *@Company Interway s.r.o. (www.interway.sk)
 *@Copyright Interway s.r.o. (c) 2001-2008
 *@author $Author: jeeff $
 *@version $Revision: 1.5 $
 *@created Date: 24.6.2008 17:25:13
 *@modified $Date: 2009/06/02 06:37:34 $
 */
public class IwcmOutputStream extends OutputStream
{
	private IwcmFile file;
	private int length = 0;// dlzka (velkost) suboru
	private byte[] buffer = null;
	private int bufferStep = 0;
	private FileOutputStream out = null;
	private boolean localClosed = false;
	private S3OutputStream s3Output;
	private boolean useDBStorage = false; // ak je false zapisuje sa na disk,ak
	private Integer pendingFatId;
	private String databasePath;

	// true do db storage
	public IwcmOutputStream(File file) throws IOException {
		this(new IwcmFile(file));
	}

	/**
	 * Opens an output stream using the file's selected storage backend.
	 * Local files are truncated immediately; S3 objects are replaced only when the stream closes successfully.
	 *
	 * @param file destination with its captured storage context
	 * @throws IOException if the local output or S3 staging file cannot be opened
	 */
	public IwcmOutputStream(IwcmFile file) throws IOException {
		this.file = file;
		if (file.isS3()) {
			s3Output = new S3OutputStream(file.s3Storage(), file.s3Key());
			return;
		}
		useDBStorage = IwcmFsDB.useDBStorage(file.getVirtualPath());
		if (useDBStorage) buffer = new byte[IwcmFsDB.getBlockSize()];
		else out = new FileOutputStream(file.getPath());
	}

	public IwcmOutputStream(String filename) throws IOException
	{
		this(filename, false);
	}

	/**
	 * Resolves a destination path and opens its configured storage for writing.
	 * Existing local files are deleted and recreated; S3 content is staged until close.
	 *
	 * @param filename destination path
	 * @param isVirtualPath true for a CMS path, false for a physical filesystem path
	 * @throws IOException if replacing the local file or opening the output or staging file fails
	 */
	public IwcmOutputStream(String filename, boolean isVirtualPath) throws IOException
	{
		IwcmFile destination = new IwcmFile(isVirtualPath ? Tools.getRealPath(filename) : filename);
		if (destination.isS3()) {
			this.file = destination;
			s3Output = new S3OutputStream(destination.s3Storage(), destination.s3Key());
			return;
		}
		if (isVirtualPath)
		{
			useDBStorage = IwcmFsDB.useDBStorage(filename);
		}
		else
		{
			useDBStorage = IwcmFsDB.useDBStorage(IwcmFsDB.getVirtualPath(filename));
		}
		if (useDBStorage)
		{
			if (isVirtualPath)
			{
				buffer=new byte[IwcmFsDB.getBlockSize()];
				this.file = new IwcmFile(new File(Tools.getRealPath(filename)));
			}
			else
			{
				buffer=new byte[IwcmFsDB.getBlockSize()];
				File f = new File(filename);
				this.file = new IwcmFile(f);
			}
		}
		else
		{
			if (!isVirtualPath)
			{
				File f = new File(filename);
				IwcmFile iwcmFile = new IwcmFile(f);
				if(iwcmFile.exists())
					if(!iwcmFile.delete())
						throw new IOException("Unable to delete file: "+filename);
				//was deleted already, no need to check !exists()
				if(!f.createNewFile())
					throw new IOException("Unable to create file: "+filename);

				out = new FileOutputStream(f);
			}
			else
			{
				File f = new File(Tools.getRealPath(filename));
				IwcmFile iwcmFile = new IwcmFile(f);
				if(iwcmFile.exists())
					if(!iwcmFile.delete())
						throw new IOException("Unable to delete file: "+filename);
				if(!f.createNewFile())
					throw new IOException("Unable to create file: "+filename);
				out = new FileOutputStream(f);
			}
		}
	}

	/**
	 * Discards S3 staging or the database entry and blocks created by this stream.
	 * Local streams close without recording the incomplete write in file history.
	 *
	 * @throws IOException if closing the stream or discarding an incomplete write fails
	 */
	public void abort() throws IOException {
		if (s3Output != null) s3Output.abort();
		else if (useDBStorage) abortDatabaseWrite();
		else if (!localClosed) {
			out.close();
			localClosed = true;
		}
	}

	@Override
	public void write(int in) throws IOException
	{
		if (s3Output != null) { s3Output.write(in); return; }
		if (useDBStorage)
		{
			ensureDatabaseStreamOpen();
			if (bufferStep == buffer.length) writeDatabaseBlock(false);
			buffer[bufferStep++] = (byte) in;
			length++;
		}
		else
		{
			out.write(in);
		}
	}

	@Override
	public void write(byte[] b, int off, int len) throws IOException
	{
		if (s3Output != null) { s3Output.write(b, off, len); return; }
		if (useDBStorage)
		{
			ensureDatabaseStreamOpen();
			Objects.checkFromIndexSize(off, len, b.length);
			for (int i = off; i < off + len; i++)
			{
				if (bufferStep == buffer.length) writeDatabaseBlock(false);
				buffer[bufferStep++] = b[i];
				length++;
			}
		}
		else
		{
			out.write(b, off, len);
		}
	}

	/**
	 * Completes the write and releases the output resources.
	 * S3 uploads staged content and saves file history once after publication. Database storage saves
	 * the final block, and local storage closes its output and saves file history.
	 *
	 * @throws IOException if the final database write, local close or S3 publication or cleanup fails
	 */
	@Override
	public void close() throws IOException
	{
		if (s3Output != null) {
			boolean published = s3Output.isPublished();
			s3Output.close();
			if (!published && s3Output.isPublished()) IwcmFsDB.saveFileHistory(file, false);
			return;
		}
		if (useDBStorage)
		{
			if (buffer == null) return;
			try
			{
				writeDatabaseBlock(true);
				// IwcmFile.exists() uses its stored path directly.
				file.setVirtualPath(databasePath);
				IwcmFsDB.getFatIdTable().put(databasePath, pendingFatId);
				file.setFatId(pendingFatId);
				pendingFatId = null;
				ClusterDB.addRefresh(IwcmFsDB.class);
			}
			finally
			{
				buffer = null;
			}
		}
		else
		{
			if (localClosed) return;
			out.close();
			localClosed = true;

			//ulozim subor aj do historie
			IwcmFsDB.saveFileHistory(file, false);
		}
	}

	/**
	 * Flushes local output or S3 staging without publishing S3 content.
	 * Database buffers are not flushed by this call.
	 *
	 * @throws IOException if flushing the underlying output fails
	 */
	@Override
	public void flush() throws IOException
	{
		if (s3Output != null) { s3Output.flush(); return; }
		if (!useDBStorage)
		{
			out.flush();
		}
	}

	private void ensureDatabaseStreamOpen() throws IOException
	{
		if (buffer == null) throw new IOException("Database output stream is closed");
	}

	private void writeDatabaseBlock(boolean lastBlock) throws IOException
	{
		// Match the physical path normalization used by IwcmInputStream.
		if (databasePath == null) databasePath = IwcmFsDB.getVirtualPath(new File(file.getPath()).getPath());
		try (Connection connection = DBPool.getConnection())
		{
			if (pendingFatId == null)
			{
				createFile(connection, databasePath);
			}
			else if (lastBlock)
			{
				try (PreparedStatement size = connection.prepareStatement("update file_fat set fsize = ? where file_fat_id = ?"))
				{
					size.setInt(1, length);
					size.setInt(2, pendingFatId);
					if (size.executeUpdate() != 1) throw new SQLException("Missing database file entry: " + databasePath);
				}
			}

			try (PreparedStatement insert = connection.prepareStatement("insert into file_data (file_fat_id,data) values (?,?)"))
			{
				insert.setInt(1, pendingFatId);
				insert.setBytes(2, bufferStep == buffer.length ? buffer : Arrays.copyOf(buffer, bufferStep));
				insert.executeUpdate();
			}
		}
		catch (SQLException | RuntimeException ex)
		{
			try { abortDatabaseWrite(); } catch (IOException cleanup) { ex.addSuppressed(cleanup); }
			throw new IOException("Cannot write database file " + databasePath, ex);
		}
		bufferStep = 0;
	}

	private void abortDatabaseWrite() throws IOException
	{
		buffer = null;
		if (pendingFatId == null) return;
		try (Connection connection = DBPool.getConnection();
				PreparedStatement data = connection.prepareStatement("delete from file_data where file_fat_id = ?");
				PreparedStatement entry = connection.prepareStatement("delete from file_fat where file_fat_id = ?"))
		{
			connection.setAutoCommit(false);
			try {
				data.setInt(1, pendingFatId);
				data.executeUpdate();
				entry.setInt(1, pendingFatId);
				entry.executeUpdate();
				connection.commit();
			} catch (SQLException ex) {
				connection.rollback();
				throw ex;
			}
		}
		catch (SQLException | RuntimeException ex)
		{
			throw new IOException("Cannot discard database file " + databasePath, ex);
		}
		pendingFatId = null;
		IwcmFsDB.loadHashTables(true);
		ClusterDB.addRefresh(IwcmFsDB.class);
	}

	private void createFile(Connection connection, String virtualPath) throws SQLException
	{
		String originalPath = IwcmFsDB.getVirtualPath(file.getPath());
		if (!originalPath.equals(virtualPath) && IwcmFsDB.getFatIdTable().containsKey(originalPath) && !new IwcmFile(file.getPath()).delete())
			throw new SQLException("Cannot replace database file " + originalPath);
		if (IwcmFsDB.getFatIdTable().containsKey(virtualPath) && !new IwcmFile(new File(file.getPath())).delete())
			throw new SQLException("Cannot replace database file " + virtualPath);

		long modified = System.currentTimeMillis();
		try (PreparedStatement insert = connection.prepareStatement(
				"insert into file_fat (file_fat_id,virtual_path,fsize,depth,last_modified) values (?,?,?,?,?)"))
		{
			int fatId = PkeyGenerator.getNextValue("file_fat_id");
			insert.setInt(1, fatId);
			insert.setString(2, virtualPath);
			insert.setLong(3, length);
			insert.setInt(4, IwcmFsDB.getDepth(virtualPath));
			insert.setLong(5, modified);
			insert.executeUpdate();
			pendingFatId = fatId;
		}
		IwcmFsDB.getModifiedTable().put(virtualPath, modified);
	}
}
